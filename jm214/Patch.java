package jm214;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.UnaryOperator;
import java.util.zip.*;

final class Patch {
    static final String PATH = "/static/js/main.e04c375d.js";
    static final String HOT_PATH = "/static/js/main.e24b45fb.js";
    static final String ROUTE_PATH = "/static/js/5169.f3744612.chunk.js";
    private static final String HASH = "b1febdd60dffb5c39370e3bfeb6f7db4d48ffbc500de332e1d8a9a16f0d4ac40";
    private static final String HOT_HASH = "ccfdc9b5064bbc67230613bf006a7b704a0b9421ea26c9e1609b2cd95dc6d7c9";
    private static final String ROUTE_HASH = "de3677b8dd70f718dfde9937a2e77adcda0e148b538347f757435d488c563329";
    private static final int SIZE = 820457;
    private static final int HOT_SIZE = 850482;
    private static final int ROUTE_SIZE = 43992;

    private static final String MAIN17 = "/static/js/main.ebdc62f7.js";
    private static final String ROUTE17 = "/static/js/5169.36c6da72.chunk.js";

    static String hotRoot(String path) {
        if (MAIN17.equals(path) || ROUTE17.equals(path)) return "files/update_2.1.17/build";
        if (HOT_PATH.equals(path) || ROUTE_PATH.equals(path)) return "files/update_2.1.15/build";
        return null;
    }

    static String patch(String js) {
        String cache = "s=JSON.parse(localStorage.getItem(\"adsList\"))||{},"
                + "l=JSON.parse(localStorage.getItem(\"adsContent\"))||{},";
        String request = "const{ad_cache_version:u}=n;if(!u)return;";
        for (String key : new String[]{cache, request}) {
            if (!js.contains(key) || js.indexOf(key) != js.lastIndexOf(key)) return js;
        }
        return js.replace(cache, "s={},l={},").replace(request, "const u=0;if(!u)return;");
    }

    static String patchRoute(String js) {
        boolean newer = js.contains("v=J.A.hostServer,f=");
        String refAnchor = newer ? "v=J.A.hostServer,f=" : "v=U.A.hostServer,f=";
        String btnAnchor = "return(0,C.jsxs)(\"button\",{className:\"border-2 border-og rounded-full w-2/5";
        String skipAnchor = newer ? "(0,U.q0)(s),l?o(2):o()" : "(0,J.q0)(s),o?n(2):n()";
        for (String key : new String[]{refAnchor, btnAnchor, skipAnchor}) {
            if (!js.contains(key) || js.indexOf(key) != js.lastIndexOf(key)) return js;
        }
        String patched = js.replace(refAnchor, "autoPicked=(0,a.useRef)(!1)," + refAnchor)
                .replace(btnAnchor, "return(0,C.jsxs)(\"button\",{ref:b=>{if(b&&t===0&&!autoPicked.current){autoPicked.current=!0;queueMicrotask(()=>{if(b.isConnected)b.click()})}},className:\"border-2 border-og rounded-full w-2/5")
                .replace(skipAnchor, newer ? "(0,U.q0)(s),o(2)" : "(0,J.q0)(s),n(2)");
        String ageBtnAnchor = "className:\"bg-og w-4/5 p-3 text-white\",disabled:k,"
                + "onClick:()=>{document.body.classList.add(\"fade\"),N(!0),"
                + "v||sessionStorage.setItem(\"state\",JSON.stringify(!0)),"
                + "setTimeout((()=>{v?h():h(2)}),400)},"
                + "children:k?(0,C.jsx)(i.A,{color:\"inherit\",size:16}):y(\"modal.age_confirmation\")";
        if (newer) {
            ageBtnAnchor = ageBtnAnchor.replace("disabled:k", "disabled:N")
                    .replace("N(!0)", "k(!0)").replace("children:k?", "children:N?");
        }
        if (!patched.contains(ageBtnAnchor) || patched.indexOf(ageBtnAnchor) != patched.lastIndexOf(ageBtnAnchor)) {
            return patched;
        }
        return patched.replace(ageBtnAnchor,
                "ref:b=>{if(b&&!b.dataset.jmAutoAge){queueMicrotask(()=>{if(b.isConnected&&!b.disabled&&!b.dataset.jmAutoAge){b.dataset.jmAutoAge=\"1\";b.click()}})}},"
                        + ageBtnAnchor);
    }

    private static byte[] verifyAndPatch(byte[] bytes, String expectedHash, UnaryOperator<String> patcher) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
            hex.append(Integer.toHexString(256 + (b & 255)).substring(1));
        if (!expectedHash.equals(hex.toString())) return null;
        String js = new String(bytes, StandardCharsets.UTF_8);
        String result = patcher.apply(js);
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
            return verifyAndPatch(bytes, HASH, Patch::patch);
        }
    }

    static byte[] loadHot(File file) throws Exception {
        if (file == null || !file.isFile()) return null;
        long len = file.length();
        String expectedHash;
        UnaryOperator<String> patcher;
        if (len == 868765) {
            expectedHash = "2ad9301ba0c22e7d6a18f8d6f2ad35b8b78cc2ad1bd1514947cdad0588ab1cb6";
            patcher = Patch::patch;
        } else if (len == 45409) {
            expectedHash = "6b76738c0a551ef4a9db56f11dec2dfd6a6761a9f6f4a1c019a43b156710525a";
            patcher = Patch::patchRoute;
        } else if (len == HOT_SIZE) {
            expectedHash = HOT_HASH;
            patcher = Patch::patch;
        } else if (len == ROUTE_SIZE) {
            expectedHash = ROUTE_HASH;
            patcher = Patch::patchRoute;
        } else {
            return null;
        }
        byte[] bytes = new byte[(int) len];
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            in.readFully(bytes);
        }
        return verifyAndPatch(bytes, expectedHash, patcher);
    }
}
