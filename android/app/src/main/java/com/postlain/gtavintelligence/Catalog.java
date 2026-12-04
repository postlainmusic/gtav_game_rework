package com.postlain.gtavintelligence;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Persistent, read-only-from-source map. All metadata is kept locally. */
final class Catalog extends SQLiteOpenHelper {
    Catalog(Context context) { super(context, "gtav_catalog.db", null, 6); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE files (relative_path TEXT PRIMARY KEY NOT NULL,"+
                "size_bytes INTEGER NOT NULL,modified_ms INTEGER NOT NULL,kind TEXT NOT NULL,"+
                "header_hex TEXT NOT NULL,inspected_ms INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX files_kind ON files(kind)");
        createArchiveTables(db);
        createMapTables(db);
        // Fresh v4 schema keeps the legacy core columns and adds native diagnostics.
        db.execSQL("ALTER TABLE rpf_archives ADD COLUMN issue_count INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE rpf_entries ADD COLUMN uncompressed_bytes INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE rpf_entries ADD COLUMN flags INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE rpf_entries ADD COLUMN encrypted INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE rpf_entries ADD COLUMN validation TEXT NOT NULL DEFAULT 'legacy_unverified'");
        db.execSQL("ALTER TABLE rpf_entries ADD COLUMN compressed INTEGER NOT NULL DEFAULT 0");
        createV5Tables(db);
        createV6Tables(db);
    }

    private static void createArchiveTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_archives("+
                "archive_path TEXT PRIMARY KEY NOT NULL,size_bytes INTEGER NOT NULL,"+
                "modified_ms INTEGER NOT NULL,entry_count INTEGER NOT NULL,"+
                "names_bytes INTEGER NOT NULL,encryption TEXT NOT NULL,"+
                "status TEXT NOT NULL,error TEXT,inspected_ms INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_entries("+
                "archive_path TEXT NOT NULL,entry_index INTEGER NOT NULL,"+
                "entry_path TEXT NOT NULL,entry_kind TEXT NOT NULL,"+
                "offset_bytes INTEGER NOT NULL,stored_bytes INTEGER NOT NULL,"+
                "PRIMARY KEY(archive_path,entry_index))");
        db.execSQL("CREATE INDEX IF NOT EXISTS rpf_entries_kind ON rpf_entries(entry_kind)");
    }

    private static void createV5Tables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS nested_archives("+
                "archive_path TEXT NOT NULL,virtual_path TEXT NOT NULL,"+
                "depth INTEGER NOT NULL,status TEXT NOT NULL,encryption TEXT NOT NULL,"+
                "entry_count INTEGER NOT NULL,issue_count INTEGER NOT NULL,error TEXT,"+
                "PRIMARY KEY(archive_path,virtual_path))");
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_resources("+
                "archive_path TEXT NOT NULL,entry_index INTEGER NOT NULL,"+
                "entry_path TEXT NOT NULL,status TEXT NOT NULL,"+
                "resource_version INTEGER NOT NULL,system_flags INTEGER NOT NULL,"+
                "graphics_flags INTEGER NOT NULL,system_bytes INTEGER NOT NULL,"+
                "graphics_bytes INTEGER NOT NULL,error TEXT,"+
                "PRIMARY KEY(archive_path,entry_index))");
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_entry_checks("+
                "archive_path TEXT NOT NULL,entry_index INTEGER NOT NULL,"+
                "decoded_bytes INTEGER NOT NULL,crc32 INTEGER NOT NULL,sha256 TEXT NOT NULL,"+
                "status TEXT NOT NULL,error TEXT,checked_ms INTEGER NOT NULL,"+
                "PRIMARY KEY(archive_path,entry_index))");
    }
    private static void createV6Tables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS rpf_resource_checks("+
                "archive_path TEXT NOT NULL,entry_index INTEGER NOT NULL,"+
                "decoded_bytes INTEGER NOT NULL,zero_padded_bytes INTEGER NOT NULL,"+
                "total_bytes INTEGER NOT NULL,crc32 INTEGER NOT NULL,sha256 TEXT NOT NULL,"+
                "status TEXT NOT NULL,checked_ms INTEGER NOT NULL,"+
                "PRIMARY KEY(archive_path,entry_index))");
    }
    private static void createMapTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS map_nodes("+
                "relative_path TEXT PRIMARY KEY NOT NULL,parent_path TEXT NOT NULL,"+
                "document_id TEXT NOT NULL,mime_type TEXT NOT NULL,is_directory INTEGER NOT NULL,"+
                "size_bytes INTEGER NOT NULL,modified_ms INTEGER NOT NULL,seen_generation INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS map_nodes_parent ON map_nodes(parent_path)");
        db.execSQL("CREATE INDEX IF NOT EXISTS map_nodes_generation ON map_nodes(seen_generation)");
        db.execSQL("CREATE TABLE IF NOT EXISTS map_nodes_staging("+
                "relative_path TEXT PRIMARY KEY NOT NULL,parent_path TEXT NOT NULL,"+
                "document_id TEXT NOT NULL,mime_type TEXT NOT NULL,is_directory INTEGER NOT NULL,"+
                "size_bytes INTEGER NOT NULL,modified_ms INTEGER NOT NULL,seen_generation INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS scan_state("+
                "id INTEGER PRIMARY KEY CHECK(id=1),tree_uri TEXT NOT NULL,"+
                "generation INTEGER NOT NULL,phase TEXT NOT NULL,complete INTEGER NOT NULL,"+
                "updated_ms INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS scan_errors("+
                "relative_path TEXT PRIMARY KEY NOT NULL,stage TEXT NOT NULL,"+
                "reason TEXT NOT NULL,updated_ms INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) {
        if(oldVersion<2) {
            createArchiveTables(db);
            db.execSQL("UPDATE files SET kind=CASE "+
                    "WHEN substr(header_hex,25,8)='4f50454e' THEN 'rpf7_open' "+
                    "WHEN substr(header_hex,25,8)='ffffef0f' THEN 'rpf7_ng' "+
                    "WHEN substr(header_hex,25,8)='f9ffff0f' THEN 'rpf7_aes' "+
                    "WHEN substr(header_hex,25,8)='00000000' THEN 'rpf7_plain' "+
                    "ELSE 'rpf7_other' END WHERE substr(header_hex,1,8)='37465052'");
        }
        if(oldVersion<3)createMapTables(db);
        if(oldVersion<4) {
            createMapTables(db);
            db.execSQL("ALTER TABLE rpf_archives ADD COLUMN issue_count INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE rpf_entries ADD COLUMN uncompressed_bytes INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE rpf_entries ADD COLUMN flags INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE rpf_entries ADD COLUMN encrypted INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE rpf_entries ADD COLUMN validation TEXT NOT NULL DEFAULT 'legacy_unverified'");
            // Re-index because Java v0.3 never stored raw flags/validation.
            db.execSQL("DELETE FROM rpf_entries");
            db.execSQL("DELETE FROM rpf_archives");
        }
        if(oldVersion<5) {
            db.execSQL("ALTER TABLE rpf_entries ADD COLUMN compressed INTEGER NOT NULL DEFAULT 0");
            createV5Tables(db);
            // v4 did not distinguish compressed data by raw 24-bit stored field.
            db.execSQL("DELETE FROM rpf_entries");
            db.execSQL("DELETE FROM rpf_archives");
        }
        if(oldVersion<6)createV6Tables(db);
    }

    static long[] totals(SQLiteDatabase db) {
        try(Cursor c=db.rawQuery("SELECT COUNT(*),COALESCE(SUM(size_bytes),0),"+
                "COALESCE(SUM(CASE WHEN kind LIKE 'rpf7_%' OR kind='rpf_unknown_header' THEN 1 ELSE 0 END),0) FROM files",null)) {
            c.moveToFirst();
            return new long[]{c.getLong(0),c.getLong(1),c.getLong(2)};
        }
    }

    static long[] archiveTotals(SQLiteDatabase db) {
        long[] result=new long[4];
        try(Cursor c=db.rawQuery("SELECT COUNT(*),"+
                "COALESCE(SUM(CASE WHEN status='indexed' THEN 1 ELSE 0 END),0),"+
                "COALESCE(SUM(CASE WHEN status='encrypted_or_unsupported' THEN 1 ELSE 0 END),0) FROM rpf_archives",null)) {
            c.moveToFirst();result[0]=c.getLong(0);result[1]=c.getLong(1);result[2]=c.getLong(2);
        }
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM rpf_entries",null)) {
            c.moveToFirst();result[3]=c.getLong(0);
        }
        return result;
    }

    static long[] mapTotals(SQLiteDatabase db) {
        try(Cursor c=db.rawQuery("SELECT COUNT(*),"+
                "COALESCE(SUM(CASE WHEN is_directory=1 THEN 1 ELSE 0 END),0),"+
                "COALESCE(SUM(CASE WHEN is_directory=0 THEN 1 ELSE 0 END),0) FROM map_nodes",null)) {
            c.moveToFirst();
            return new long[]{c.getLong(0),c.getLong(1),c.getLong(2)};
        }
    }
}
