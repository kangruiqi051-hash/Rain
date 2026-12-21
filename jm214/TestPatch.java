package jm214;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class TestPatch {
    private static final int EXPECTED_ORIG_SIZE = 820457;
    private static final String OLD_CACHE =
            "s=JSON.parse(localStorage.getItem(\"adsList\"))||{},"
                    + "l=JSON.parse(localStorage.getItem(\"adsContent\"))||{},";
    private static final String NEW_CACHE = "s={},l={},";
    private static final String OLD_REQUEST = "const{ad_cache_version:u}=n;if(!u)return;";
    private static final String NEW_REQUEST = "const u=0;if(!u)return;";

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: java jm214.TestPatch <jmcomic.apk> <output.js>");
            System.exit(1);
        }

        String apkPath = args[0];
        Path outputPath = Path.of(args[1]);

        byte[] patchedBytes = Patch.load(apkPath);
        check(patchedBytes != null && patchedBytes.length > 0,
                "Patch.load returned null or empty bytes (check APK version, path, size, and SHA-256)");

        int expectedDelta = (OLD_CACHE.length() - NEW_CACHE.length())
                + (OLD_REQUEST.length() - NEW_REQUEST.length());
        check(patchedBytes.length == EXPECTED_ORIG_SIZE - expectedDelta,
                "Unexpected patched byte length: " + patchedBytes.length
                        + " (expected " + (EXPECTED_ORIG_SIZE - expectedDelta) + ")");

        String patched = new String(patchedBytes, StandardCharsets.UTF_8);
        check(!patched.contains(OLD_CACHE), "Original ads cache snippet still present");
        check(!patched.contains(OLD_REQUEST), "Original ad request snippet still present");
        check(patched.contains(NEW_CACHE), "Patched ads cache snippet missing");
        check(patched.contains(NEW_REQUEST), "Patched ad request snippet missing");

        // Unrelated and malformed inputs must remain unchanged.
        String unrelated = "console.log('unchanged');";
        check(unrelated.equals(Patch.patch(unrelated)), "Unrelated input was modified");
        String onlyCache = OLD_CACHE + "void 0;";
        check(onlyCache.equals(Patch.patch(onlyCache)), "Input missing request snippet was modified");
        String onlyRequest = "void 0;" + OLD_REQUEST;
        check(onlyRequest.equals(Patch.patch(onlyRequest)), "Input missing cache snippet was modified");
        String duplicated = OLD_CACHE + OLD_CACHE + OLD_REQUEST;
        check(duplicated.equals(Patch.patch(duplicated)), "Input with duplicate cache snippet was modified");

        // Idempotency: patching again or reloading must produce identical output.
        check(patched.equals(Patch.patch(patched)), "Patch.patch is not idempotent on patched output");
        byte[] secondLoad = Patch.load(apkPath);
        check(Arrays.equals(patchedBytes, secondLoad), "Patch.load is not idempotent");

        Path parent = outputPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(outputPath, patchedBytes);

        System.out.println("PASS: patched bytes=" + patchedBytes.length + ", wrote " + outputPath);
    }
}
