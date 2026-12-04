package com.postlain.gtavintelligence;

import java.util.Locale;

/** Header signatures are byte-ordered on disk; never infer archive support by extension alone. */
public final class Magic {
    private Magic() { }
    public static String classify(byte[] b, int n, String filename) {
        if (n >= 4 && (b[0] & 255) == 0x7f && b[1] == 'E' && b[2] == 'L' && b[3] == 'F') return "elf";
        // RPF7 is little-endian 0x52504637 => 37 46 50 52 on disk ("7FPR").
        if (n >= 16 && b[0]=='7' && b[1]=='F' && b[2]=='P' && b[3]=='R') {
            long flag = u32(b,12);
            if (flag == 0x4e45504fL) return "rpf7_open";
            if (flag == 0x0fefffffL) return "rpf7_ng";
            if (flag == 0x0ffffff9L) return "rpf7_aes";
            if (flag == 0) return "rpf7_plain";
            return "rpf7_other";
        }
        if (n >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4) return "zip";
        if (n >= 4 && b[0] == 'd' && b[1] == 'e' && b[2] == 'x' && b[3] == '\n') return "dex";
        if (n >= 2 && b[0] == 'M' && b[1] == 'Z') return "pe";
        if (filename.toLowerCase(Locale.ROOT).endsWith(".rpf")) return "rpf_unknown_header";
        return "unknown";
    }
    static long u32(byte[] b, int at) {
        return ((long)b[at] & 255) | (((long)b[at + 1] & 255) << 8)
             | (((long)b[at + 2] & 255) << 16) | (((long)b[at + 3] & 255) << 24);
    }
    public static String toHex(byte[] b, int n) {
        final char[] h = "0123456789abcdef".toCharArray();
        char[] out = new char[n * 2];
        for (int i = 0; i < n; i++) {
            int v = b[i] & 255;
            out[i * 2] = h[v >>> 4]; out[i * 2 + 1] = h[v & 15];
        }
        return new String(out);
    }
}
