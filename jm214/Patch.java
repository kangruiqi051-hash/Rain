package jm214;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.zip.*;

final class Patch {
    static final String PATH = "/static/js/main.e04c375d.js";
    static final String HOT_PATH = "/static/js/main.e24b45fb.js";
    private static final String HASH = "b1febdd60dffb5c39370e3bfeb6f7db4d48ffbc500de332e1d8a9a16f0d4ac40";
    private static final String HOT_HASH = "ccfdc9b5064bbc67230613bf006a7b704a0b9421ea26c9e1609b2cd95dc6d7c9";
    private static final int SIZE = 820457;
    private static final int HOT_SIZE = 850482;

    static String patch(String js) {
        String cache = "s=JSON.parse(localStorage.getItem(\"adsList\"))||{},"
                + "l=JSON.parse(localStorage.getItem(\"adsContent\"))||{},";
        String request = "const{ad_cache_version:u}=n;if(!u)return;";
        for (String key : new String[]{cache, request}) {
            if (!js.contains(key) || js.indexOf(key) != js.lastIndexOf(key)) return js;
        }
        return js.replace(cache, "s={},l={},").replace(request, "const u=0;if(!u)return;");
    }

    private static byte[] verifyAndPatch(byte[] bytes, String expectedHash) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
            hex.append(Integer.toHexString(256 + (b & 255)).substring(1));
        if (!expectedHash.equals(hex.toString())) return null;
        String js = new String(bytes, StandardCharsets.UTF_8);
        String result = patch(js);
        return result.equals(js) ? null : result.getBytes(StandardCharsets.UTF_8);
    }

    // Read a separate copy so failures never consume the WebView stream.
    static byte[] load(String apk) throws Exception {
        try (ZipFile zip = new ZipFile(apk)) {
            ZipEntry file = zip.getEntry("assets/public" + PATH);
            if (file == null || file.getSize() != SIZE) return null;
            byte[] bytes = new byte[(int) file.getSize()];
            try (DataInputStream in = new DataInputStream(zip.getInputStream(file))) {
                in.readFully(bytes);
            }
            return verifyAndPatch(bytes, HASH);
        }
    }

    static byte[] loadHot(File file) throws Exception {
        if (file == null || !file.isFile() || file.length() != HOT_SIZE) return null;
        byte[] bytes = new byte[(int) file.length()];
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            in.readFully(bytes);
        }
        return verifyAndPatch(bytes, HOT_HASH);
    }
}
