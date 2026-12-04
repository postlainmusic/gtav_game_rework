package com.postlain.gtavintelligence;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.provider.DocumentsContract;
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
        db.delete("nested_archives","archive_path=?",new String[]{path});
        db.delete("rpf_resources","archive_path=?",new String[]{path});
        db.delete("rpf_entry_checks","archive_path=?",new String[]{path});
        db.delete("rpf_resource_checks","archive_path=?",new String[]{path});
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
            row.put("compressed",e.getBoolean("compressed")?1:0);
            row.put("validation",e.getString("validation"));
            if(db.insertWithOnConflict("rpf_entries",null,row,SQLiteDatabase.CONFLICT_REPLACE)<0)
                throw new java.io.IOException("Archive member insert failed");
        }
        JSONArray resourceHeaders=result.optJSONArray("resource_headers");
        if(resourceHeaders!=null)for(int i=0;i<resourceHeaders.length();i++){
            JSONObject e=resourceHeaders.getJSONObject(i);
            ContentValues row=new ContentValues();
            row.put("archive_path",path);
            row.put("entry_index",e.getInt("index"));
            row.put("entry_path",e.getString("path"));
            row.put("status",e.getString("status"));
            row.put("resource_version",e.getLong("version"));
            row.put("system_flags",e.getLong("system_flags"));
            row.put("graphics_flags",e.getLong("graphics_flags"));
            row.put("system_bytes",e.getLong("system_bytes"));
            row.put("graphics_bytes",e.getLong("graphics_bytes"));
            if(e.has("error"))row.put("error",e.getString("error"));
            if(db.insertWithOnConflict("rpf_resources",null,row,SQLiteDatabase.CONFLICT_REPLACE)<0)
                throw new java.io.IOException("Resource header insert failed");
        }
        JSONArray nested=result.optJSONArray("nested_archives");
        if(nested!=null)for(int i=0;i<nested.length();i++){
            JSONObject n=nested.getJSONObject(i);
            ContentValues row=new ContentValues();
            row.put("archive_path",path);
            row.put("virtual_path",n.getString("path"));
            row.put("depth",n.getInt("depth"));
            row.put("status",n.getString("status"));
            row.put("encryption",n.optString("encryption",""));
            row.put("entry_count",n.optLong("entry_count",0));
            row.put("issue_count",n.optLong("issues",0));
            if(n.has("error"))row.put("error",n.getString("error"));
            if(db.insertWithOnConflict("nested_archives",null,row,SQLiteDatabase.CONFLICT_REPLACE)<0)
                throw new java.io.IOException("Nested archive metadata insert failed");
        }
    }

    // Decodes RSC7 page stream with a 64 MiB bound and returns normalized SHA-256.
    static String verifyResourceSample(ContentResolver resolver, Uri tree, SQLiteDatabase db) throws Exception {
        String archive,id,name;
        int index;
        long size;
        try(Cursor c=db.rawQuery(
                "SELECT r.archive_path,m.document_id,a.size_bytes,r.entry_index,r.entry_path "+
                "FROM rpf_resources r JOIN map_nodes m ON m.relative_path=r.archive_path "+
                "JOIN rpf_archives a ON a.archive_path=r.archive_path "+
                "WHERE r.status='rsc7_header_verified' AND "+
                "(r.system_bytes+r.graphics_bytes) BETWEEN 1 AND 67108864 "+
                "ORDER BY CASE WHEN lower(r.entry_path) LIKE '%.ytd' THEN 0 ELSE 1 END,"+
                "(r.system_bytes+r.graphics_bytes) ASC LIMIT 1",null)){
            if(!c.moveToFirst())return "No eligible RSC7 resource header available.";
            archive=c.getString(0);id=c.getString(1);size=c.getLong(2);
            index=c.getInt(3);name=c.getString(4);
        }
        JSONObject result=NativeRpf.verifyResource(
                resolver,DocumentsContract.buildDocumentUriUsingTree(tree,id),size,index);
        ContentValues value=new ContentValues();
        value.put("archive_path",archive);value.put("entry_index",index);
        value.put("decoded_bytes",result.getLong("decoded_bytes"));
        value.put("zero_padded_bytes",result.getLong("zero_padded_bytes"));
        value.put("total_bytes",result.getLong("total_bytes"));
        value.put("crc32",result.getLong("crc32"));
        value.put("sha256",result.getString("sha256"));
        value.put("status","rsc7_page_stream_decoded");
        value.put("checked_ms",System.currentTimeMillis());
        if(db.insertWithOnConflict("rpf_resource_checks",null,value,SQLiteDatabase.CONFLICT_REPLACE)<0)
            throw new java.io.IOException("Cannot store resource stream checksum");
        return "RSC7 decoded: "+archive+"!/"+name+
                "\nInflated "+result.getLong("decoded_bytes")+
                ", zero padded "+result.getLong("zero_padded_bytes")+
                "\nSHA-256 "+result.getString("sha256")+
                "\nTyped YTD/YDR asset parsing: NOT IMPLEMENTED";
    }

    // Decodes one eligible real entry on-device and records a diagnostic CRC32.
    // This is not a reference SHA-256 comparison or full-dataset verification.
    static String verifySample(ContentResolver resolver, Uri tree, SQLiteDatabase db) throws Exception {
        String archive,id,entryName;
        int index;
        long size;
        try(android.database.Cursor c=db.rawQuery(
                "SELECT e.archive_path,m.document_id,a.size_bytes,e.entry_index,e.entry_path "+
                "FROM rpf_entries e JOIN map_nodes m ON m.relative_path=e.archive_path "+
                "JOIN rpf_archives a ON a.archive_path=e.archive_path "+
                "WHERE e.entry_kind='binary' AND e.validation='verified_structure' "+
                "AND e.encrypted=0 AND e.flags=0 AND e.uncompressed_bytes BETWEEN 1 AND 67108864 "+
                "ORDER BY e.compressed DESC,e.uncompressed_bytes ASC LIMIT 1",null)) {
            if(!c.moveToFirst())return "No eligible binary entry found for sample decode.";
            archive=c.getString(0);id=c.getString(1);size=c.getLong(2);
            index=c.getInt(3);entryName=c.getString(4);
        }
        Uri uri=DocumentsContract.buildDocumentUriUsingTree(tree,id);
        JSONObject result=NativeRpf.verifyEntry(resolver,uri,size,index);
        ContentValues value=new ContentValues();
        value.put("archive_path",archive);
        value.put("entry_index",index);
        value.put("decoded_bytes",result.getLong("decoded_bytes"));
        value.put("crc32",result.getLong("crc32"));
        value.put("sha256",result.getString("sha256"));
        value.put("status","decoded_crc32");
        value.put("checked_ms",System.currentTimeMillis());
        if(db.insertWithOnConflict("rpf_entry_checks",null,value,SQLiteDatabase.CONFLICT_REPLACE)<0)
            throw new java.io.IOException("Cannot persist decode diagnostic");
        return "Decoded sample: "+archive+"!/"+entryName+
                "\nBytes "+result.getLong("decoded_bytes")+
                ", CRC32 "+Long.toHexString(result.getLong("crc32"))+
                "\nSHA-256 "+result.getString("sha256")+
                "\nIndependent content verification: NOT DONE";
    }
}
