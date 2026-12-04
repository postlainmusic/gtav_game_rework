package com.postlain.gtavintelligence;

import java.util.Locale;

/** Pure Java magic-byte classifier; extensions are never trusted as proof of decoding. */
public final class Magic {
    private Magic() { }
    public static String classify(byte[] b, int n, String filename) {
        if (n >= 4 && (b[0] & 255) == 0x7f && b[1] == 'E' && b[2] == 'L' && b[3] == 'F') return "elf";
        if (n >= 4 && b[0] == 'R' && b[1] == 'P' && b[2] == 'F' && b[3] >= '0' && b[3] <= '9') return "rpf_signature";
        if (n >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4) return "zip";
        if (n >= 4 && b[0] == 'd' && b[1] == 'e' && b[2] == 'x' && b[3] == '\n') return "dex";
        if (n >= 2 && b[0] == 'M' && b[1] == 'Z') return "pe";
        if (filename.toLowerCase(Locale.ROOT).endsWith(".rpf")) return "rpf_unknown_header";
        return "unknown";
    }
    public static String toHex(byte[] b, int n) {
        final char[] h = "0123456789abcdef".toCharArray();
        char[] out = new char[n * 2];
        for (int i = 0; i < n; i++) {
            int v = b[i] & 255;
            out[i * 2] = h[v >>> 4];
            out[i * 2 + 1] = h[v & 15];
        }
        return new String(out);
    }
}
