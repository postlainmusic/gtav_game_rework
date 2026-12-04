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
    private static native String verifyEntryFd(int fd, long bytes, int entryIndex) throws IOException;

    static JSONObject verifyEntry(ContentResolver resolver, Uri uri, long bytes, int index) throws Exception {
        try (ParcelFileDescriptor pfd = resolver.openFileDescriptor(uri, "r")) {
            if (pfd == null) throw new IOException("SAF descriptor unavailable");
            return new JSONObject(verifyEntryFd(pfd.getFd(), bytes, index));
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
