package com.postlain.gtavintelligence;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Stored in private app storage. Source game content is never copied. */
final class Catalog extends SQLiteOpenHelper {
    Catalog(Context context) { super(context, "gtav_catalog.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE files (" +
                "relative_path TEXT PRIMARY KEY NOT NULL, size_bytes INTEGER NOT NULL," +
                "modified_ms INTEGER NOT NULL, kind TEXT NOT NULL, header_hex TEXT NOT NULL," +
                "inspected_ms INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX files_kind ON files(kind)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Explicit migration required");
    }

    static long[] totals(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*), COALESCE(SUM(size_bytes),0)," +
                "COALESCE(SUM(CASE WHEN kind LIKE 'rpf%' THEN 1 ELSE 0 END),0) FROM files", null)) {
            c.moveToFirst();
            return new long[] {c.getLong(0), c.getLong(1), c.getLong(2)};
        }
    }
}
