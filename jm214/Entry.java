package jm214;

import android.net.Uri;
import android.util.Log;
import android.webkit.*;
import io.github.libxposed.api.XposedModule;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class Entry extends XposedModule {
    private static final String TAG = "JM214";
    private static final int MAX_DIAG_LOGS = 8;

    @Override public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || !"com.a7m3p9xv.t6qk2z8.app".equals(param.getPackageName())) return;
        try {
            Class<?> client = param.getClassLoader().loadClass("com.getcapacitor.P");
            Method method = client.getDeclaredMethod("f", WebResourceRequest.class);
            if (method.getReturnType() != WebResourceResponse.class) return;
            String apk = param.getApplicationInfo().sourceDir;
            AtomicInteger diagCount = new AtomicInteger();
            hook(method).intercept(chain -> {
                WebResourceResponse response = (WebResourceResponse) chain.proceed();
                try {
                    WebResourceRequest req = (WebResourceRequest) chain.getArg(0);
                    if (req == null) return response;
                    Uri uri = req.getUrl();
                    if (uri == null) return response;
                    boolean isLocal = "localhost".equalsIgnoreCase(uri.getHost());
                    String path = uri.getPath();
                    if (path != null
                            && diagCount.get() < MAX_DIAG_LOGS && diagCount.getAndIncrement() < MAX_DIAG_LOGS) {
                        int sep = path.lastIndexOf('/');
                        String name = sep >= 0 ? path.substring(sep + 1) : path;
                        String status = response == null ? "null" : Integer.toString(response.getStatusCode());
                        log(Log.INFO, TAG, "resource=" + (name.matches("main[.][a-f0-9]+[.]js") ? name : "other") + " local=" + isLocal
                                + " main=" + req.isForMainFrame() + " status=" + status);
                    }
                    if (!isLocal || !"GET".equals(req.getMethod()) || (!Patch.PATH.equals(path) && !Patch.HOT_PATH.equals(path))) {
                        return response;
                    }
                    byte[] data = Patch.HOT_PATH.equals(path) ? Patch.loadHot(new java.io.File(
                            param.getApplicationInfo().dataDir, "files/update_2.1.15/build" + path)) : Patch.load(apk);
                    if (data == null) {
                        log(Log.WARN, TAG, "Skipped unknown bundle");
                        return response;
                    }
                    Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                    if (response != null && response.getResponseHeaders() != null) {
                        headers.putAll(response.getResponseHeaders());
                    }
                    headers.remove("ETag");
                    headers.remove("Content-Encoding");
                    headers.put("Content-Length", Integer.toString(data.length));
                    headers.put("Cache-Control", "no-store");
                    String mime = response != null && response.getMimeType() != null
                            && !response.getMimeType().isEmpty()
                            ? response.getMimeType() : "application/javascript";
                    WebResourceResponse result = new WebResourceResponse(mime,
                            "UTF-8", 200, "OK", headers, new ByteArrayInputStream(data));
                    if (response != null) {
                        InputStream old = response.getData();
                        if (old != null) try { old.close(); } catch (IOException ignored) {}
                    }
                    log(Log.INFO, TAG, "Patched " + path);
                    return result;
                } catch (Exception e) {
                    log(Log.ERROR, TAG, "Patch failed", e);
                    return response;
                }
            });
            log(Log.INFO, TAG, "Installed P.f v1.2");
        } catch (Exception | LinkageError e) {
            log(Log.WARN, TAG, "Unsupported build or hook failure", e);
        }
    }
}
