package com.postlain.gtavintelligence;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.util.JsonWriter;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.zip.GZIPOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    private static final int PICK=1,EXPORT=2;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancel=new AtomicBoolean();
    private volatile boolean running;
    private Uri folder;
    private TextView status;
    private Button pick,scan,stop,export,verify,resourceVerify,graphicsProbe;
    private Catalog catalog;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        catalog=new Catalog(this);
        SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        String saved=prefs.getString("tree",null);
        if(saved!=null)folder=Uri.parse(saved);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(13,17,26));
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(22*getResources().getDisplayMetrics().density);
        root.setPadding(pad,pad,pad,pad);scroll.addView(root);
        root.addView(text("GTA V REWORK DATA ENGINE v0.7",22,true));
        root.addView(text("Map first • Analyze second • Read-only • Offline • No root",14,false));
        root.addView(text("Stage 1 stores all folders and file locations. Stage 2 reads only changed headers and bounded RPF tables using native random access. No game payload is copied.",14,false));
        pick=button(root,"1. Choose GTA V directory",v->choose());
        scan=button(root,"2. Map filesystem then analyze RPF",v->begin());
        stop=button(root,"Cancel scan",v->cancel.set(true));
        verify=button(root,"3. Verify one decoded GTA V entry",v->verifySample());
        resourceVerify=button(root,"4. Verify one RSC7 resource",v->verifyResource());
        graphicsProbe=button(root,"5. Probe Vulkan capability",v->probeGraphics());
        export=button(root,"6. Export compressed JSON report",v->chooseExport());
        status=text("",14,false);root.addView(status);
        setContentView(scroll);render();
    }
    private TextView text(String value,int sp,boolean bold) {
        TextView v=new TextView(this);v.setText(value);v.setTextSize(sp);
        v.setTextColor(Color.WHITE);v.setPadding(0,12,0,14);
        if(bold)v.setTypeface(null,Typeface.BOLD);
        return v;
    }
    private Button button(LinearLayout root,String label,View.OnClickListener callback) {
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);
        b.setOnClickListener(callback);root.addView(b);return b;
    }
    private void render() {
        scan.setEnabled(!running&&folder!=null);pick.setEnabled(!running);
        stop.setEnabled(running);export.setEnabled(!running);verify.setEnabled(!running&&folder!=null);resourceVerify.setEnabled(!running&&folder!=null);graphicsProbe.setEnabled(!running);
        status.setText(folder==null?"No folder selected":"Folder granted: "+folder.getLastPathSegment());
    }
    private void choose() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i,PICK);
    }
    private void chooseExport() {
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("application/gzip");i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE,"gtav-rework-v07-report.json.gz");
        startActivityForResult(i,EXPORT);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(request==PICK) {
            try {
                getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                String previous=getPreferences(MODE_PRIVATE).getString("tree",null);
                folder=uri;getPreferences(MODE_PRIVATE).edit().putString("tree",uri.toString()).apply();
                if(previous!=null&&!previous.equals(uri.toString())) {
                    catalog.close();deleteDatabase("gtav_catalog.db");catalog=new Catalog(this);
                }
                render();
            }catch(Exception e){status.setText("Folder permission error: "+e.getMessage());}
        } else if(request==EXPORT) {
            running=true;render();worker.execute(()->{
                String message;
                try{exportReport(uri);message="Report exported successfully.";}
                catch(Exception e){message="Export failed: "+e.getMessage();}
                final String done=message;
                runOnUiThread(()->{running=false;render();status.setText(done);});
            });
        }
    }
    private void verifySample() {
        if(folder==null||running)return;
        running=true;render();
        Uri tree=folder;
        worker.execute(()->{
            String message;
            try {
                message=ArchiveIndex.verifySample(getContentResolver(),tree,catalog.getWritableDatabase());
            }catch(Exception e){message="Native sample verification failed: "+e.getMessage();}
            final String done=message;
            runOnUiThread(()->{running=false;render();status.setText(done);});
        });
    }
    private void verifyResource() {
        if(folder==null||running)return;
        running=true;render();
        Uri tree=folder;
        worker.execute(()->{
            String message;
            try{message=ArchiveIndex.verifyResourceSample(
                    getContentResolver(),tree,catalog.getWritableDatabase());}
            catch(Exception e){message="RSC7 verification failed: "+e.getMessage();}
            final String done=message;
            runOnUiThread(()->{running=false;render();status.setText(done);});
        });
    }
    private void probeGraphics() {
        if(running)return;
        running=true;render();
        worker.execute(()->{
            String message;
            try{
                org.json.JSONObject result=NativeGraphics.inspect();
                getPreferences(MODE_PRIVATE).edit()
                        .putString("graphics_probe_json",result.toString()).apply();
                message="Vulkan probe: "+result.toString(2)+
                        "\nNote: capability only, renderer not yet implemented";
            }catch(Exception e){message="Vulkan probe failed: "+e.getMessage();}
            final String done=message;
            runOnUiThread(()->{running=false;render();status.setText(done);});
        });
    }
    private void begin() {
        if(folder==null||running)return;
        cancel.set(false);running=true;render();
        Uri tree=folder;
        worker.execute(()->{
            String message;
            try{
                TreeScanner.Result r=TreeScanner.scan(getContentResolver(),tree,
                        catalog.getWritableDatabase(),cancel,
                        note->runOnUiThread(()->status.setText(note)));
                long[] totals=Catalog.totals(catalog.getReadableDatabase());
                long[] archives=Catalog.archiveTotals(catalog.getReadableDatabase());
                message=(r.cancelled?"Cancelled; previous complete map retained.":
                        r.mapComplete?(r.archiveErrors>0?"Map saved; archive analysis PARTIAL.":"Map saved; archive inspection finished."):"Map incomplete; analysis not started.")+
                        "\nMapped "+r.mappedFiles+" files, "+r.directories+" dirs."+
                        "\nAnalyzed "+r.walked+" files; changed "+r.updated+
                        "; unchanged "+r.unchanged+"; errors "+r.errors+
                        "\nRPF archives: "+archives[0]+"; OPEN indexed: "+archives[1]+
                        "; encrypted/unsupported: "+archives[2]+
                        "; inner entries: "+archives[3]+
                        "\nCached source files "+totals[0]+", bytes "+totals[1]+".";
            }catch(Exception e){message="Scan error: "+e.getMessage();}
            final String done=message;
            runOnUiThread(()->{running=false;render();status.setText(done);});
        });
    }
    private void exportReport(Uri uri)throws Exception {
        try(OutputStream os=getContentResolver().openOutputStream(uri,"w")) {
            if(os==null)throw new java.io.IOException("Cannot open report destination");
            try(JsonWriter out=new JsonWriter(new OutputStreamWriter(new GZIPOutputStream(os),java.nio.charset.StandardCharsets.UTF_8))) {
                SQLiteDatabase db=catalog.getReadableDatabase();
                long[] totals=Catalog.totals(db),archives=Catalog.archiveTotals(db),map=Catalog.mapTotals(db);
                out.beginObject();
                out.name("schema_version").value(7);
                out.name("source").value("local-read-only-saf");
                try(Cursor state=db.rawQuery("SELECT phase,complete,generation FROM scan_state WHERE id=1",null)){
                    if(state.moveToFirst()) {
                        out.name("scan_phase").value(state.getString(0));
                        out.name("map_complete").value(state.getInt(1)!=0);
                        out.name("map_generation").value(state.getLong(2));
                    }
                }
                String probeJson=getPreferences(MODE_PRIVATE).getString("graphics_probe_json",null);
                if(probeJson!=null)out.name("vulkan_probe_json").value(probeJson);
                out.name("mapped_nodes").value(map[0]);
                out.name("mapped_directories").value(map[1]);
                out.name("mapped_files").value(map[2]);
                out.name("files").value(totals[0]);out.name("bytes").value(totals[1]);
                out.name("rpf_candidates").value(totals[2]);
                out.name("archive_records").value(archives[0]);
                out.name("indexed_archive_tables").value(archives[1]);
                out.name("encrypted_archive_tables").value(archives[2]);
                out.name("indexed_inner_entries").value(archives[3]);
                out.name("file_map").beginArray();
                try(Cursor c=db.rawQuery("SELECT relative_path,parent_path,mime_type,is_directory,"+
                        "size_bytes,modified_ms FROM map_nodes ORDER BY relative_path",null)) {
                    while(c.moveToNext()) {
                        out.beginObject();out.name("path").value(c.getString(0));
                        out.name("parent").value(c.getString(1));out.name("mime").value(c.getString(2));
                        out.name("directory").value(c.getInt(3)!=0);
                        out.name("bytes").value(c.getLong(4));out.name("modified_ms").value(c.getLong(5));
                        out.endObject();
                    }
                }out.endArray();
                out.name("entries").beginArray();
                try(Cursor c=db.rawQuery("SELECT relative_path,size_bytes,modified_ms,kind,header_hex FROM files ORDER BY relative_path",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("path").value(c.getString(0));
                        out.name("bytes").value(c.getLong(1));
                        out.name("modified_ms").value(c.getLong(2));
                        out.name("kind").value(c.getString(3));out.name("header_hex").value(c.getString(4));
                        out.endObject();
                    }
                }out.endArray();
                out.name("archives").beginArray();
                try(Cursor c=db.rawQuery("SELECT archive_path,entry_count,names_bytes,encryption,status,error,issue_count FROM rpf_archives ORDER BY archive_path",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("archive").value(c.getString(0));
                        out.name("entry_count").value(c.getLong(1));
                        out.name("names_bytes").value(c.getLong(2));
                        out.name("encryption").value(c.getString(3));
                        out.name("status").value(c.getString(4));
                        if(!c.isNull(5))out.name("error").value(c.getString(5));
                        out.name("issues").value(c.getInt(6));
                        out.endObject();
                    }
                }out.endArray();
                out.name("archive_entries").beginArray();
                try(Cursor c=db.rawQuery("SELECT archive_path,entry_index,entry_path,entry_kind,offset_bytes,stored_bytes,uncompressed_bytes,flags,encrypted,validation,compressed FROM rpf_entries ORDER BY archive_path,entry_index",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("archive").value(c.getString(0));
                        out.name("index").value(c.getLong(1));out.name("path").value(c.getString(2));
                        out.name("kind").value(c.getString(3));
                        out.name("asset_category").value(AssetKinds.of(c.getString(2)));
                        out.name("offset_bytes").value(c.getLong(4));
                        out.name("stored_bytes").value(c.getLong(5));
                        out.name("uncompressed_bytes").value(c.getLong(6));
                        out.name("flags").value(c.getLong(7));
                        out.name("encrypted").value(c.getInt(8)!=0);
                        out.name("validation").value(c.getString(9));
                        out.name("compressed").value(c.getInt(10)!=0);out.endObject();
                    }
                }out.endArray();
                out.name("scan_errors").beginArray();
                try(Cursor c=db.rawQuery("SELECT relative_path,stage,reason FROM scan_errors ORDER BY relative_path",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("path").value(c.getString(0));
                        out.name("stage").value(c.getString(1));
                        out.name("reason").value(c.getString(2));out.endObject();
                    }
                }out.endArray();
                out.name("rsc7_resource_headers").beginArray();
                try(Cursor c=db.rawQuery("SELECT archive_path,entry_index,entry_path,status,resource_version,system_flags,graphics_flags,system_bytes,graphics_bytes,error FROM rpf_resources ORDER BY archive_path,entry_index",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("archive").value(c.getString(0));
                        out.name("index").value(c.getLong(1));out.name("path").value(c.getString(2));
                        out.name("status").value(c.getString(3));out.name("version").value(c.getLong(4));
                        out.name("system_flags").value(c.getLong(5));out.name("graphics_flags").value(c.getLong(6));
                        out.name("system_bytes").value(c.getLong(7));out.name("graphics_bytes").value(c.getLong(8));
                        if(!c.isNull(9))out.name("error").value(c.getString(9));
                        out.endObject();
                    }
                }out.endArray();
                out.name("nested_archives").beginArray();
                try(Cursor c=db.rawQuery("SELECT archive_path,virtual_path,depth,status,encryption,entry_count,issue_count,error FROM nested_archives ORDER BY archive_path,virtual_path",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("archive").value(c.getString(0));
                        out.name("path").value(c.getString(1));
                        out.name("depth").value(c.getLong(2));out.name("status").value(c.getString(3));
                        out.name("encryption").value(c.getString(4));
                        out.name("entry_count").value(c.getLong(5));out.name("issues").value(c.getLong(6));
                        if(!c.isNull(7))out.name("error").value(c.getString(7));
                        out.endObject();
                    }
                }out.endArray();
                out.name("decoded_samples").beginArray();
                try(Cursor c=db.rawQuery("SELECT archive_path,entry_index,decoded_bytes,crc32,status,checked_ms,sha256 FROM rpf_entry_checks ORDER BY checked_ms",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("archive").value(c.getString(0));
                        out.name("index").value(c.getLong(1));out.name("decoded_bytes").value(c.getLong(2));
                        out.name("crc32").value(c.getLong(3));
                        out.name("status").value(c.getString(4));out.name("checked_ms").value(c.getLong(5));
                        out.name("sha256").value(c.getString(6));
                        out.endObject();
                    }
                }out.endArray();
                out.name("decoded_resource_samples").beginArray();
                try(Cursor c=db.rawQuery("SELECT archive_path,entry_index,decoded_bytes,zero_padded_bytes,total_bytes,crc32,sha256,status,checked_ms FROM rpf_resource_checks ORDER BY checked_ms",null)){
                    while(c.moveToNext()){
                        out.beginObject();out.name("archive").value(c.getString(0));
                        out.name("index").value(c.getLong(1));
                        out.name("decoded_bytes").value(c.getLong(2));
                        out.name("zero_padded_bytes").value(c.getLong(3));
                        out.name("total_bytes").value(c.getLong(4));
                        out.name("crc32").value(c.getLong(5));
                        out.name("sha256").value(c.getString(6));
                        out.name("status").value(c.getString(7));
                        out.name("checked_ms").value(c.getLong(8));out.endObject();
                    }
                }out.endArray();out.endObject();
            }
        }
    }
    @Override protected void onDestroy(){cancel.set(true);worker.shutdown();super.onDestroy();}
}
