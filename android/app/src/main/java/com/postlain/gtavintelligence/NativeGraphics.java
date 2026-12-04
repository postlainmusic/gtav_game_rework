package com.postlain.gtavintelligence;
import org.json.JSONObject;
/** Capability-only Vulkan probe; does not imply rendering has been implemented. */
final class NativeGraphics {
    private NativeGraphics(){}
    static {System.loadLibrary("gtav_rpf");}
    private static native String probeNative();
    static JSONObject inspect() throws Exception {
        return new JSONObject(probeNative());
    }
}
