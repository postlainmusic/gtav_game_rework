package com.postlain.gtavintelligence;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** SQLite is private to the app. No game payload bytes are persisted. */
final class Catalog extends SQLiteOpenHelper {
    Catalog(Context context) { super(context,"gtav_catalog.db",null,2); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE files (" +
                "relative_path TEXT PRIMARY KEY NOT NULL, size_bytes INTEGER NOT NULL," +
                "modified_ms INTEGER NOT NULL, kind TEXT NOT NULL, header_hex TEXT NOT NULL," +
                "inspected_ms INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX files_kind ON files(kind)");
        createArchiveTables(db);
    }

    private static void createArchiveTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_archives(" +
                "archive_path TEXT PRIMARY KEY NOT NULL," +
                "size_bytes INTEGER NOT NULL,modified_ms INTEGER NOT NULL," +
                "entry_count INTEGER NOT NULL,names_bytes INTEGER NOT NULL," +
                "encryption TEXT NOT NULL,status TEXT NOT NULL,error TEXT," +
                "inspected_ms INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_entries(" +
                "archive_path TEXT NOT NULL,entry_index INTEGER NOT NULL," +
                "entry_path TEXT NOT NULL,entry_kind TEXT NOT NULL," +
                "offset_bytes INTEGER NOT NULL,stored_bytes INTEGER NOT NULL," +
                "PRIMARY KEY(archive_path,entry_index))");
        db.execSQL("CREATE INDEX IF NOT EXISTS rpf_entries_kind ON rpf_entries(entry_kind)");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) {
        if(oldVersion==1 && newVersion>=2) {
            createArchiveTables(db);
            // Import old v0.1.0 scan metadata using the already stored 32-byte header:
            // archived contents must still be scanned separately.
            db.execSQL("UPDATE files SET kind=CASE " +
                    "WHEN substr(header_hex,25,8)='4f50454e' THEN 'rpf7_open' " +
                    "WHEN substr(header_hex,25,8)='ffffef0f' THEN 'rpf7_ng' " +
                    "WHEN substr(header_hex,25,8)='f9ffff0f' THEN 'rpf7_aes' " +
                    "WHEN substr(header_hex,25,8)='00000000' THEN 'rpf7_plain' " +
                    "ELSE 'rpf7_other' END " +
                    "WHERE substr(header_hex,1,8)='37465052'");
        } else throw new IllegalStateException("Unsupported database schema");
    }
    static long[] totals(SQLiteDatabase db) {
        try(Cursor c=db.rawQuery("SELECT COUNT(*),COALESCE(SUM(size_bytes),0)," +
                "COALESCE(SUM(CASE WHEN kind LIKE 'rpf7_%' OR kind='rpf_unknown_header' THEN 1 ELSE 0 END),0) FROM files",null)) {
            c.moveToFirst();
            return new long[]{c.getLong(0),c.getLong(1),c.getLong(2)};
        }
    }
    static long[] archiveTotals(SQLiteDatabase db) {
        long[] result=new long[4];
        try(Cursor c=db.rawQuery("SELECT COUNT(*),COALESCE(SUM(CASE WHEN status='indexed' THEN 1 ELSE 0 END),0)," +
                "COALESCE(SUM(CASE WHEN status='encrypted_or_unsupported' THEN 1 ELSE 0 END),0) FROM rpf_archives",null)) {
            c.moveToFirst();result[0]=c.getLong(0);result[1]=c.getLong(1);result[2]=c.getLong(2);
        }
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM rpf_entries",null)) {
            c.moveToFirst();result[3]=c.getLong(0);
        }
        return result;
    }
}
