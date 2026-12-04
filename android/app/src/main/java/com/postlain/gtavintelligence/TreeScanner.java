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

/** SAF-only, read-only inventory plus bounded RPF7 metadata table parser. */
final class TreeScanner {
    interface Progress { void update(String text); }
    static final class Result {
        long walked,updated,unchanged,errors,bytes,archives,archiveErrors;
        boolean cancelled;
    }
    private static final class Folder {
        final Uri uri;final String prefix;
        Folder(Uri uri,String prefix){this.uri=uri;this.prefix=prefix;}
    }
    static Result scan(ContentResolver resolver,Uri tree,SQLiteDatabase db,
                       AtomicBoolean cancel,Progress progress) {
        Result out=new Result();
        ArrayDeque<Folder> pending=new ArrayDeque<>();
        Set<String> directories=new HashSet<>();
        String rootId=DocumentsContract.getTreeDocumentId(tree);
        pending.push(new Folder(DocumentsContract.buildDocumentUriUsingTree(tree,rootId),""));
        final long started=SystemClock.elapsedRealtime();
        db.beginTransaction();
        int operations=0;
        try {
            while(!pending.isEmpty() && !cancel.get()) {
                Folder folder=pending.pop();
                if(!directories.add(folder.uri.toString())) continue;
                Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(folder.uri));
                String[] cols={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,
                        Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED};
                try(Cursor cursor=resolver.query(children,cols,null,null,null)) {
                    if(cursor==null){out.errors++;continue;}
                    while(cursor.moveToNext()) {
                        if(cancel.get()) break;
                        String id=cursor.getString(0),name=cursor.getString(1),mime=cursor.getString(2);
                        if(id==null || name==null || mime==null){out.errors++;continue;}
                        String relative=folder.prefix+name;
                        Uri file=DocumentsContract.buildDocumentUriUsingTree(tree,id);
                        if(Document.MIME_TYPE_DIR.equals(mime)) {
                            pending.push(new Folder(file,relative+"/"));continue;
                        }
                        long size=cursor.isNull(3)?-1:cursor.getLong(3);
                        long modified=cursor.isNull(4)?0:cursor.getLong(4);
                        out.walked++;
                        if(size>0) out.bytes+=size;
                        try {
                            String kind;
                            if(unchanged(db,relative,size,modified)) {
                                out.unchanged++;
                                kind=existingKind(db,relative);
                            } else {
                                byte[] head=new byte[32];
                                int n=0;
                                try(InputStream input=resolver.openInputStream(file)) {
                                    if(input==null) throw new java.io.IOException("No input stream");
                                    while(n<head.length) {
                                        int got=input.read(head,n,head.length-n);
                                        if(got<0) break;
                                        if(got==0) {
                                            int one=input.read();
                                            if(one<0) break;
                                            head[n++]=(byte)one;
                                        } else n+=got;
                                    }
                                }
                                kind=Magic.classify(head,n,name);
                                ContentValues values=new ContentValues();
                                values.put("relative_path",relative);
                                values.put("size_bytes",size);
                                values.put("modified_ms",modified);
                                values.put("kind",kind);
                                values.put("header_hex",Magic.toHex(head,n));
                                values.put("inspected_ms",System.currentTimeMillis());
                                db.insertWithOnConflict("files",null,values,SQLiteDatabase.CONFLICT_REPLACE);
                                out.updated++;
                                operations++;
                            }
                            if(kind!=null && kind.startsWith("rpf7_")) {
                                try {
                                    if(!ArchiveIndex.current(db,relative,size,modified)) {
                                        ArchiveIndex.inspect(resolver,file,db,relative,size,modified);
                                        out.archives++;operations++;
                                    }
                                } catch(Exception err) {
                                    // Continue indexing other archives. Failed archives remain
                                    // uncached and are retried on the next scan.
                                    out.errors++;out.archiveErrors++;
                                }
                            }
                        } catch(Exception ex) {out.errors++;}
                        if(operations>=128) {
                            db.setTransactionSuccessful();db.endTransaction();db.beginTransaction();
                            operations=0;
                        }
                        if(out.walked%25==0 && SystemClock.elapsedRealtime()-started>0)
                            progress.update("Files: "+out.walked+" | Archive tables: "+out.archives+
                                    " | Errors: "+out.errors);
                    }
                } catch(Exception ex){out.errors++;}
            }
            out.cancelled=cancel.get();
            db.setTransactionSuccessful();
        } finally {if(db.inTransaction()) db.endTransaction();}
        return out;
    }
    private static boolean unchanged(SQLiteDatabase db,String path,long size,long modified) {
        if(size<0||modified<=0) return false;
        try(Cursor c=db.rawQuery("SELECT size_bytes,modified_ms FROM files WHERE relative_path=?",
                new String[]{path})) {
            return c.moveToFirst() && c.getLong(0)==size && c.getLong(1)==modified;
        }
    }
    private static String existingKind(SQLiteDatabase db,String path) {
        try(Cursor c=db.rawQuery("SELECT kind FROM files WHERE relative_path=?",new String[]{path})) {
            return c.moveToFirst()?c.getString(0):null;
        }
    }
}
