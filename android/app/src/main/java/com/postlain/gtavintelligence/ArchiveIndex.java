package com.postlain.gtavintelligence;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;

/** Reads 64-bit archive ranges through native pread on an SAF read-only descriptor. */
final class ArchiveIndex {
    private ArchiveIndex() {}
    static boolean current(SQLiteDatabase db, String path, long size, long modified) {
        if(size<0 || modified<=0) return false;
        try(Cursor c=db.rawQuery("SELECT size_bytes,modified_ms,status FROM rpf_archives WHERE archive_path=?",
                new String[]{path})) {
            if(!c.moveToFirst()) return false;
            String status=c.getString(2);
            return c.getLong(0)==size && c.getLong(1)==modified &&
                ("indexed".equals(status)||"partial_unverified".equals(status)||
                 "encrypted_or_unsupported".equals(status));
        }
    }
    static void inspect(ContentResolver resolver, Uri uri, SQLiteDatabase db,
                        String path, long size, long modified) throws Exception {
        if(current(db,path,size,modified)) return;
        JSONObject result=NativeRpf.inspect(resolver,uri,size);
        JSONArray entries=result.getJSONArray("entries");
        db.delete("rpf_entries","archive_path=?",new String[]{path});
        ContentValues a=new ContentValues();
        a.put("archive_path",path);
        a.put("size_bytes",size);
        a.put("modified_ms",modified);
        a.put("entry_count",result.getLong("entry_count"));
        a.put("names_bytes",result.getLong("names_bytes"));
        a.put("encryption",result.getString("encryption"));
        a.put("status",result.getString("status"));
        a.put("issue_count",result.getInt("issues"));
        a.putNull("error");
        a.put("inspected_ms",System.currentTimeMillis());
        if(db.insertWithOnConflict("rpf_archives",null,a,SQLiteDatabase.CONFLICT_REPLACE)<0)
            throw new java.io.IOException("Archive metadata insert failed");
        for(int i=0;i<entries.length();i++) {
            JSONObject e=entries.getJSONObject(i);
            ContentValues row=new ContentValues();
            row.put("archive_path",path);
            row.put("entry_index",e.getInt("index"));
            row.put("entry_path",e.getString("path"));
            row.put("entry_kind",e.getString("kind"));
            row.put("offset_bytes",e.getLong("offset_bytes"));
            row.put("stored_bytes",e.getLong("stored_bytes"));
            row.put("uncompressed_bytes",e.getLong("uncompressed_bytes"));
            row.put("flags",e.getLong("flags"));
            row.put("encrypted",e.getBoolean("encrypted")?1:0);
            row.put("validation",e.getString("validation"));
            if(db.insertWithOnConflict("rpf_entries",null,row,SQLiteDatabase.CONFLICT_REPLACE)<0)
                throw new java.io.IOException("Archive member insert failed");
        }
    }
}
