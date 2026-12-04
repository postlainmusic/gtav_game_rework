package com.postlain.gtavintelligence;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.os.SystemClock;

import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SAF-only scanner. Files are read-only; only their first 32 bytes are opened.
 * Existing unchanged files are skipped. Interrupted scans can resume safely.
 */
final class TreeScanner {
    interface Progress { void update(String text); }
    static final class Result {
        long walked, updated, unchanged, errors, bytes;
        boolean cancelled;
    }
    private static final class Folder {
        final Uri uri; final String prefix;
        Folder(Uri uri, String prefix) { this.uri = uri; this.prefix = prefix; }
    }

    static Result scan(ContentResolver resolver, Uri tree, SQLiteDatabase db,
                       AtomicBoolean cancel, Progress progress) {
        Result out = new Result();
        ArrayDeque<Folder> pending = new ArrayDeque<>();
        Set<String> directories = new HashSet<>();
        String rootId = DocumentsContract.getTreeDocumentId(tree);
        pending.push(new Folder(DocumentsContract.buildDocumentUriUsingTree(tree, rootId), ""));
        final long started = SystemClock.elapsedRealtime();
        db.beginTransaction();
        int operations = 0;
        try {
            while (!pending.isEmpty() && !cancel.get()) {
                Folder folder = pending.pop();
                if (!directories.add(folder.uri.toString())) continue;
                Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
                        tree, DocumentsContract.getDocumentId(folder.uri));
                String[] cols = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
                        Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE,
                        Document.COLUMN_LAST_MODIFIED};
                try (Cursor cursor = resolver.query(children, cols, null, null, null)) {
                    if (cursor == null) { out.errors++; continue; }
                    while (cursor.moveToNext()) {
                        if (cancel.get()) break;
                        String id = cursor.getString(0);
                        String name = cursor.getString(1);
                        String mime = cursor.getString(2);
                        if (id == null || name == null || mime == null) { out.errors++; continue; }
                        String rel = folder.prefix + name;
                        Uri item = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                        if (Document.MIME_TYPE_DIR.equals(mime)) {
                            pending.push(new Folder(item, rel + "/"));
                            continue;
                        }
                        long size = cursor.isNull(3) ? -1 : cursor.getLong(3);
                        long modified = cursor.isNull(4) ? 0 : cursor.getLong(4);
                        out.walked++;
                        if (size > 0) out.bytes += size;
                        try {
                            if (unchanged(db, rel, size, modified)) out.unchanged++;
                            else {
                                byte[] head = new byte[32];
                                int n = 0;
                                try (InputStream input = resolver.openInputStream(item)) {
                                    if (input == null) throw new java.io.IOException("No stream");
                                    while (n < head.length) {
                                        int got = input.read(head, n, head.length - n);
                                        if (got < 0) break;
                                        if (got == 0) break;
                                        n += got;
                                    }
                                }
                                ContentValues values = new ContentValues();
                                values.put("relative_path", rel);
                                values.put("size_bytes", size);
                                values.put("modified_ms", modified);
                                values.put("kind", Magic.classify(head, n, name));
                                values.put("header_hex", Magic.toHex(head, n));
                                values.put("inspected_ms", System.currentTimeMillis());
                                db.insertWithOnConflict("files", null, values, SQLiteDatabase.CONFLICT_REPLACE);
                                out.updated++;
                                operations++;
                            }
                        } catch (Exception ex) { out.errors++; }
                        if (operations >= 128) {
                            db.setTransactionSuccessful();
                            db.endTransaction();
                            db.beginTransaction();
                            operations = 0;
                        }
                        if (out.walked % 100 == 0 && SystemClock.elapsedRealtime() - started > 0) {
                            progress.update("Files: " + out.walked + " | Updated: " + out.updated
                                    + " | Errors: " + out.errors);
                        }
                    }
                } catch (Exception ex) { out.errors++; }
            }
            out.cancelled = cancel.get();
            db.setTransactionSuccessful();
        } finally { if (db.inTransaction()) db.endTransaction(); }
        return out;
    }

    private static boolean unchanged(SQLiteDatabase db, String rel, long size, long modified) {
        if (size < 0 || modified <= 0) return false;
        try (Cursor c = db.rawQuery(
                "SELECT size_bytes,modified_ms FROM files WHERE relative_path=?",
                new String[] {rel})) {
            return c.moveToFirst() && c.getLong(0) == size && c.getLong(1) == modified;
        }
    }
}
