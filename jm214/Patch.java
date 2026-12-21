package jm214;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.zip.*;

final class Patch {
    static final String PATH = "/static/js/main.e04c375d.js";
    private static final String HASH = "b1febdd60dffb5c39370e3bfeb6f7db4d48ffbc500de332e1d8a9a16f0d4ac40";

    static String patch(String js) {
        String cache = "s=JSON.parse(localStorage.getItem(\"adsList\"))||{},"
                + "l=JSON.parse(localStorage.getItem(\"adsContent\"))||{},";
        String request = "const{ad_cache_version:u}=n;if(!u)return;";
        for (String key : new String[]{cache, request}) {
            if (!js.contains(key) || js.indexOf(key) != js.lastIndexOf(key)) return js;
        }
        return js.replace(cache, "s={},l={},").replace(request, "const u=0;if(!u)return;");
    }

    // Read a separate copy so failures never consume the WebView stream.
    static byte[] load(String apk) throws Exception {
        try (ZipFile zip = new ZipFile(apk)) {
            ZipEntry file = zip.getEntry("assets/public" + PATH);
            if (file == null || file.getSize() != 820457) return null;
            byte[] bytes = new byte[(int) file.getSize()];
            try (DataInputStream in = new DataInputStream(zip.getInputStream(file))) {
                in.readFully(bytes);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
                hex.append(Integer.toHexString(256 + (b & 255)).substring(1));
            if (!HASH.equals(hex.toString())) return null;
            String js = new String(bytes, StandardCharsets.UTF_8);
            String result = patch(js);
            return result.equals(js) ? null : result.getBytes(StandardCharsets.UTF_8);
        }
    }
}
