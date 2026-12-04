package com.postlain.gtavintelligence;

import android.os.ParcelFileDescriptor;
import android.content.ContentResolver;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;

/** JNI bridge. Uses a read-only seekable SAF descriptor, never copies archive payloads. */
final class NativeRpf {
    private NativeRpf() {}
    static { System.loadLibrary("gtav_rpf"); }
    private static native String inspectFd(int fd, long bytes) throws IOException;
    private static native String verifyEntryFd(int fd, long bytes, int entryIndex,
                                                java.security.MessageDigest digest) throws IOException;

    private static native String verifyResourceFd(int fd, long bytes, int index,
                                                   java.security.MessageDigest digest) throws IOException;
    static JSONObject verifyResource(ContentResolver resolver, Uri uri, long bytes, int index) throws Exception {
        try(ParcelFileDescriptor pfd=resolver.openFileDescriptor(uri,"r")){
            if(pfd==null)throw new IOException("SAF resource descriptor unavailable");
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            JSONObject result=new JSONObject(verifyResourceFd(pfd.getFd(),bytes,index,digest));
            byte[] hash=digest.digest();
            char[] chars=new char[hash.length*2];
            final char[] hex="0123456789abcdef".toCharArray();
            for(int i=0;i<hash.length;i++){
                chars[i*2]=hex[(hash[i]>>>4)&15];
                chars[i*2+1]=hex[hash[i]&15];
            }
            result.put("sha256",new String(chars));
            return result;
        }
    }
    static JSONObject verifyEntry(ContentResolver resolver, Uri uri, long bytes, int index) throws Exception {
        try (ParcelFileDescriptor pfd = resolver.openFileDescriptor(uri, "r")) {
            if (pfd == null) throw new IOException("SAF descriptor unavailable");
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            JSONObject result=new JSONObject(verifyEntryFd(pfd.getFd(),bytes,index,digest));
            byte[] hash=digest.digest();
            char[] chars=new char[hash.length*2];
            final char[] hex="0123456789abcdef".toCharArray();
            for(int i=0;i<hash.length;i++){
                chars[i*2]=hex[(hash[i]>>>4)&15];
                chars[i*2+1]=hex[hash[i]&15];
            }
            result.put("sha256",new String(chars));
            return result;
        }
    }
    static JSONObject inspect(ContentResolver resolver, Uri uri, long bytes) throws Exception {
        try (ParcelFileDescriptor pfd = resolver.openFileDescriptor(uri, "r")) {
            if (pfd == null) throw new IOException("SAF file descriptor unavailable");
            // Native pread handles short reads and validates each 64-bit extent.
            return new JSONObject(inspectFd(pfd.getFd(), bytes));
        }
    }
}
