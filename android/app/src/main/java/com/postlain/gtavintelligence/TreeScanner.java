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
 * Two-stage scanner: first map the entire SAF hierarchy without opening payload
 * streams, then inspect only the files named in the completed map.
 */
final class TreeScanner {
    interface Progress { void update(String text); }
    static final class Result {
        long walked,updated,unchanged,errors,bytes,archives,archiveErrors;
        long directories,mappedFiles;
        boolean cancelled,mapComplete;
    }
    private static final class Folder {
        final String id,path;
        Folder(String id,String path){this.id=id;this.path=path;}
    }
    static Result scan(ContentResolver resolver,Uri tree,SQLiteDatabase db,
                       AtomicBoolean cancel,Progress progress) {
        Result out=new Result();
        final String root=tree.toString();
        final long generation=System.currentTimeMillis();
        final long started=SystemClock.elapsedRealtime();
        // Staging ensures a cancelled map never overwrites the previous valid one.
        db.delete("map_nodes_staging",null,null);
        recordPhase(db,root,generation,"mapping",false);
        ArrayDeque<Folder> pending=new ArrayDeque<>();
        Set<String> directories=new HashSet<>();
        pending.push(new Folder(DocumentsContract.getTreeDocumentId(tree),""));
        try {
            // PHASE 1: build the full directory/file map before reading any file.
            while(!pending.isEmpty()&&!cancel.get()) {
                Folder folder=pending.pop();
                if(!directories.add(folder.id))continue;
                Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,folder.id);
                String[] cols={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,
                        Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED};
                try(Cursor cursor=resolver.query(children,cols,null,null,null)) {
                    if(cursor==null)throw new java.io.IOException("Provider returned no listing");
                    db.beginTransaction();
                    try {
                        while(cursor.moveToNext()&&!cancel.get()) {
                            String id=cursor.getString(0),name=cursor.getString(1),mime=cursor.getString(2);
                            if(id==null||name==null||mime==null||name.indexOf('/')>=0) {
                                out.errors++;continue;
                            }
                            String relative=folder.path+name;
                            boolean isDir=Document.MIME_TYPE_DIR.equals(mime);
                            long size=cursor.isNull(3)?-1:cursor.getLong(3);
                            long modified=cursor.isNull(4)?0:cursor.getLong(4);
                            ContentValues row=new ContentValues();
                            row.put("relative_path",relative);
                            row.put("parent_path",folder.path.isEmpty()?"":folder.path.substring(0,folder.path.length()-1));
                            row.put("document_id",id);row.put("mime_type",mime);
                            row.put("is_directory",isDir?1:0);row.put("size_bytes",size);
                            row.put("modified_ms",modified);row.put("seen_generation",generation);
                            if(db.insertWithOnConflict("map_nodes_staging",null,row,SQLiteDatabase.CONFLICT_REPLACE)<0)
                                throw new java.io.IOException("Cannot save map entry");
                            if(isDir){out.directories++;pending.push(new Folder(id,relative+"/"));}
                            else {out.mappedFiles++;if(size>0)out.bytes+=size;}
                        }
                        db.setTransactionSuccessful();
                    } finally {db.endTransaction();}
                } catch(Exception ex) {
                    out.errors++;
                    recordError(db,folder.path,"mapping",ex);
                }
                if((out.mappedFiles+out.directories)%25==0 && SystemClock.elapsedRealtime()>=started)
                    progress.update("Phase 1/2: mapping "+out.mappedFiles+" files, "+out.directories+" dirs");
            }
            out.cancelled=cancel.get();
            if(out.cancelled||out.errors>0) {
                recordPhase(db,root,generation,out.cancelled?"cancelled":"mapping_incomplete",false);
                return out; // Never analyze an incomplete map or prune its old records.
            }
            // Atomic publication of the new complete map and cache reconciliation.
            db.beginTransaction();
            try {
                db.execSQL("DELETE FROM rpf_entries WHERE archive_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM nested_archives WHERE archive_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM rpf_resources WHERE archive_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM rpf_resource_checks WHERE archive_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM rpf_entry_checks WHERE archive_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM rpf_archives WHERE archive_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM files WHERE relative_path NOT IN "+
                        "(SELECT relative_path FROM map_nodes_staging WHERE is_directory=0)");
                db.execSQL("DELETE FROM map_nodes");
                db.execSQL("INSERT INTO map_nodes SELECT * FROM map_nodes_staging");
                db.execSQL("DELETE FROM map_nodes_staging");
                db.execSQL("DELETE FROM scan_errors WHERE stage='mapping'");
                db.setTransactionSuccessful();
            } finally {db.endTransaction();}
            out.mapComplete=true;
            recordPhase(db,root,generation,"analyzing",true);
            progress.update("Map saved: "+out.mappedFiles+" files, "+out.directories+" dirs. Phase 2/2: analyzing.");
            // PHASE 2: stream only small headers and bounded RPF table metadata.
            try(Cursor c=db.rawQuery("SELECT relative_path,document_id,size_bytes,modified_ms "+
                    "FROM map_nodes WHERE is_directory=0 ORDER BY relative_path",null)) {
                while(c.moveToNext()&&!cancel.get()) {
                    String relative=c.getString(0),id=c.getString(1);
                    long size=c.getLong(2),modified=c.getLong(3);
                    Uri file=DocumentsContract.buildDocumentUriUsingTree(tree,id);
                    out.walked++;
                    try {
                        String kind;
                        if(unchanged(db,relative,size,modified)) {
                            kind=existingKind(db,relative);out.unchanged++;
                        } else {
                            byte[] head=new byte[32];int n=0;
                            try(InputStream input=resolver.openInputStream(file)) {
                                if(input==null)throw new java.io.IOException("No input stream");
                                while(n<head.length) {
                                    int got=input.read(head,n,head.length-n);
                                    if(got<0)break;
                                    if(got==0){int b=input.read();if(b<0)break;head[n++]=(byte)b;}
                                    else n+=got;
                                }
                            }
                            kind=Magic.classify(head,n,relative);
                            ContentValues row=new ContentValues();
                            row.put("relative_path",relative);row.put("size_bytes",size);
                            row.put("modified_ms",modified);row.put("kind",kind);
                            row.put("header_hex",Magic.toHex(head,n));
                            row.put("inspected_ms",System.currentTimeMillis());
                            if(db.insertWithOnConflict("files",null,row,SQLiteDatabase.CONFLICT_REPLACE)<0)
                                throw new java.io.IOException("Cannot store file header");
                            out.updated++;
                        }
                        if(kind!=null&&kind.startsWith("rpf7_")&&!cancel.get()) {
                            try{
                                if(!ArchiveIndex.current(db,relative,size,modified)) {
                                    db.beginTransaction();
                                    try {
                                        ArchiveIndex.inspect(resolver,file,db,relative,size,modified);
                                        db.setTransactionSuccessful();
                                    }finally{db.endTransaction();}
                                    out.archives++;
                                }
                                db.delete("scan_errors","relative_path=?",new String[]{relative});
                            }catch(Exception err){
                                out.errors++;out.archiveErrors++;
                                recordError(db,relative,"archive",err);
                            }
                        } else {
                            db.delete("scan_errors","relative_path=?",new String[]{relative});
                        }
                    }catch(Exception ex){
                        out.errors++;recordError(db,relative,"header",ex);
                    }
                    if(out.walked%25==0)
                        progress.update("Phase 2/2: "+out.walked+"/"+out.mappedFiles+
                                " files; RPF "+out.archives+"; errors "+out.errors);
                }
            }
            out.cancelled=cancel.get();
            recordPhase(db,root,generation,out.cancelled?"cancelled":out.archiveErrors>0?"analysis_partial":"complete",true);
        }catch(Exception fatal){
            out.errors++;
            recordError(db,"","scan",fatal);
            recordPhase(db,root,generation,"failed",out.mapComplete);
        }
        return out;
    }

    private static void recordPhase(SQLiteDatabase db,String uri,long gen,String phase,boolean complete) {
        ContentValues row=new ContentValues();row.put("id",1);row.put("tree_uri",uri);
        row.put("generation",gen);row.put("phase",phase);row.put("complete",complete?1:0);
        row.put("updated_ms",System.currentTimeMillis());
        db.insertWithOnConflict("scan_state",null,row,SQLiteDatabase.CONFLICT_REPLACE);
    }
    private static void recordError(SQLiteDatabase db,String path,String stage,Exception err) {
        ContentValues row=new ContentValues();
        row.put("relative_path",path);row.put("stage",stage);
        String msg=err.getClass().getSimpleName()+": "+String.valueOf(err.getMessage());
        row.put("reason",msg.length()>400?msg.substring(0,400):msg);
        row.put("updated_ms",System.currentTimeMillis());
        db.insertWithOnConflict("scan_errors",null,row,SQLiteDatabase.CONFLICT_REPLACE);
    }
    private static boolean unchanged(SQLiteDatabase db,String path,long size,long modified) {
        if(size<0||modified<=0)return false;
        try(Cursor c=db.rawQuery("SELECT size_bytes,modified_ms FROM files WHERE relative_path=?",
                new String[]{path})) {
            return c.moveToFirst()&&c.getLong(0)==size&&c.getLong(1)==modified;
        }
    }
    private static String existingKind(SQLiteDatabase db,String path) {
        try(Cursor c=db.rawQuery("SELECT kind FROM files WHERE relative_path=?",new String[]{path})) {
            return c.moveToFirst()?c.getString(0):null;
        }
    }
}
