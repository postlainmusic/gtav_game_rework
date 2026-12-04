package com.postlain.gtavintelligence;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import java.io.InputStream;

/** Reads OPEN RPF7 directory tables through SAF without unpacking source archives. */
final class ArchiveIndex {
    private ArchiveIndex() { }
    static boolean current(SQLiteDatabase db,String path,long size,long modified) {
        if(size<0 || modified<=0) return false;
        try(Cursor c=db.rawQuery("SELECT size_bytes,modified_ms,status FROM rpf_archives WHERE archive_path=?",
                new String[]{path})) {
            if(!c.moveToFirst()) return false;
            String status=c.getString(2);
            return c.getLong(0)==size && c.getLong(1)==modified &&
                ("indexed".equals(status)||"encrypted_or_unsupported".equals(status));
        }
    }
    static void inspect(ContentResolver resolver,Uri uri,SQLiteDatabase db,
                        String path,long size,long modified) throws Exception {
        if(current(db,path,size,modified)) return;
        Rpf7Reader.Result result;
        try(InputStream input=resolver.openInputStream(uri)) {
            if(input==null) throw new java.io.IOException("SAF stream unavailable");
            result=Rpf7Reader.read(input,size);
        }
        // SQLite writes are in the outer scan transaction. If scanning is interrupted,
        // the transaction boundary keeps each archive header/index consistent.
        db.delete("rpf_entries","archive_path=?",new String[]{path});
        ContentValues archive=new ContentValues();
        archive.put("archive_path",path);
        archive.put("size_bytes",size);
        archive.put("modified_ms",modified);
        archive.put("entry_count",result.entryCount);
        archive.put("names_bytes",result.namesBytes);
        archive.put("encryption",result.encryption);
        archive.put("status",result.status);
        archive.putNull("error");
        archive.put("inspected_ms",System.currentTimeMillis());
        db.insertWithOnConflict("rpf_archives",null,archive,SQLiteDatabase.CONFLICT_REPLACE);
        for(Rpf7Reader.Entry e:result.entries) {
            ContentValues row=new ContentValues();
            row.put("archive_path",path);
            row.put("entry_index",e.index);
            row.put("entry_path",e.path);
            row.put("entry_kind",e.kind);
            row.put("offset_bytes",e.offsetBytes);
            row.put("stored_bytes",e.storedBytes);
            db.insertWithOnConflict("rpf_entries",null,row,SQLiteDatabase.CONFLICT_REPLACE);
        }
    }
}
