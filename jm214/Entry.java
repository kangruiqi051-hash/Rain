package jm214;

import android.util.Log;
import android.webkit.*;
import io.github.libxposed.api.XposedModule;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;

public final class Entry extends XposedModule {
    private static final String TAG = "JM214";

    @Override public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || !"com.a7m3p9xv.t6qk2z8.app".equals(param.getPackageName())) return;
        try {
            Class<?> server = param.getClassLoader().loadClass("com.getcapacitor.P");
            Method method = server.getDeclaredMethod("f", WebResourceRequest.class);
            if (method.getReturnType() != WebResourceResponse.class) return;
            String apk = param.getApplicationInfo().sourceDir;
            hook(method).intercept(chain -> {
                WebResourceResponse response = (WebResourceResponse) chain.proceed();
                if (response == null || response.getStatusCode() != 200) return response;
                try {
                    WebResourceRequest req = (WebResourceRequest) chain.getArg(0);
                    if (!"GET".equals(req.getMethod()) || !"localhost".equals(req.getUrl().getHost())
                            || !Patch.PATH.equals(req.getUrl().getPath())) return response;
                    byte[] data = Patch.load(apk);
                    if (data == null) {
                        log(Log.WARN, TAG, "Skipped unknown bundle");
                        return response;
                    }
                    Map<String,String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                    if (response.getResponseHeaders() != null) headers.putAll(response.getResponseHeaders());
                    headers.remove("ETag");
                    headers.remove("Content-Encoding");
                    headers.put("Content-Length", Integer.toString(data.length));
                    headers.put("Cache-Control", "no-store");
                    WebResourceResponse result = new WebResourceResponse(response.getMimeType(),
                            "UTF-8", 200, "OK", headers, new ByteArrayInputStream(data));
                    InputStream old = response.getData();
                    if (old != null) try { old.close(); } catch (IOException ignored) {}
                    log(Log.INFO, TAG, "Patched main.e04c375d.js");
                    return result;
                } catch (Exception e) {
                    log(Log.ERROR, TAG, "Patch failed", e);
                    return response;
                }
            });
            log(Log.INFO, TAG, "Installed P.f");
        } catch (Exception | LinkageError e) {
            log(Log.WARN, TAG, "Unsupported build or hook failure", e);
        }
    }
}
