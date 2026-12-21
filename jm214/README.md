# jm214

独立的非官方 LSPosed 模块，用于本地拦截 JMComic 2.1.14 的广告缓存读取与广告请求触发。本模块与 Rain 分开安装。请在 LSPosed 中启用本模块，勾选 JMComic 后强行停止并重新打开 JMComic。模块从已安装的 APK 读取本地脚本，不包含应用资源。

## 作用域

- 目标包名：`com.a7m3p9xv.t6qk2z8.app`（见 `META-INF/xposed/scope.list`）
- API 声明：libxposed API `102`，`staticScope=true`
- 模块包名：`io.github.kangruiqi051hash.jm214`（`minSdkVersion=28`，`targetSdkVersion=36`）

## 日志

LSPosed 日志标签：`JM214`

- `INFO`：`Installed P.f`（Hook 安装成功）、`Patched main.e04c375d.js`（成功返回替换后的脚本）
- `WARN`：`Skipped unknown bundle`（目标资源不存在、长度或 SHA-256 不匹配，已跳过）、`Unsupported build or hook failure`（目标类/方法不匹配或 Hook 失败）
- `ERROR`：`Patch failed`（替换过程中出现异常）

## 限制

- 仅匹配 APK 内固定路径 `assets/public/static/js/main.e04c375d.js`，且要求原始字节数为 `820457`、SHA-256 与硬编码值完全一致；其他版本或已改动包会自动跳过。
- 依赖目标类与方法签名 `com.getcapacitor.P#f(WebResourceRequest)`，若上游混淆或结构变化会失效。
- 仅将本地 `adsList`/`adsContent` 缓存读取替换为空对象并将 `ad_cache_version` 置为 `0`，不修改原始 APK，也不处理绕过该本地服务的请求。

## 测试命令

在仓库根目录执行（需替换为你自己的 JMComic APK 路径）：

```powershell
javac -encoding UTF-8 -d jm214/build/test jm214/Patch.java jm214/TestPatch.java
java -cp jm214/build/test jm214.TestPatch "你的JMComic.apk" jm214/build/test/main.patched.js
node --check jm214/build/test/main.patched.js
```

`TestPatch` 会调用 `Patch.load` 并校验：返回结果非空且长度符合预期、目标特征已替换、无关/不完整/重复输入保持不变、二次执行幂等，最后输出补丁后的 JS 供 `node --check` 校验语法。

## 构建

使用 `jm214/build.ps1` 构建输出 `build/jm214.apk`，环境要求：

- JDK 21
- Android SDK 36
