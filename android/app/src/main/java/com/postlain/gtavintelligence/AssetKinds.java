package com.postlain.gtavintelligence;

import java.util.Locale;

/**
 * Metadata-only classifier. File extensions describe candidate resource families,
 * not proof that the payload is valid or can be decoded.
 */
public final class AssetKinds {
    private AssetKinds() {}
    public static String of(String path) {
        String p=path.toLowerCase(Locale.ROOT);
        int pos=p.lastIndexOf('.');
        if(pos<0)return "unknown";
        String ext=p.substring(pos);
        switch(ext) {
            case ".ytd":case ".dds":case ".png":case ".jpg":case ".jpeg":
                return "texture";
            case ".ydr":case ".ydd":case ".yft":
                return "model";
            case ".ybn":return "collision";
            case ".ymap":case ".ytyp":case ".ynv":case ".ynd":
                return "world";
            case ".ycd":case ".yed":case ".yfd":case ".ybd":
                return "animation";
            case ".awc":case ".rel":case ".wem":
                return "audio";
            case ".ysc":case ".lua":return "script";
            case ".fxc":case ".fx":case ".cso":return "shader";
            case ".ypt":return "particles";
            case ".gfx":return "ui";
            case ".rpf":return "archive";
            case ".meta":case ".xml":case ".pso":case ".dat":case ".json":
                return "metadata";
            default:return "unknown";
        }
    }
}
