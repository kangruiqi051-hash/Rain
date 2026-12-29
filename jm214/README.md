# jm214

独立的非官方 LSPosed 模块，用于本地拦截 JMComic 2.1.14 壳及 2.1.15、2.1.17 热更新脚本的广告缓存读取与广告请求触发。本模块与 Rain 分开安装。请在 LSPosed 中启用本模块，勾选 JMComic 后强行停止并重新打开 JMComic。模块从已安装的 APK 或本地热更新脚本读取资源，不包含应用资源。

## 作用域

- 目标包名：`com.a7m3p9xv.t6qk2z8.app`（见 `META-INF/xposed/scope.list`）
- API 声明：libxposed API `102`，`staticScope=true`
- 模块包名：`io.github.kangruiqi051hash.jm214`（`minSdkVersion=28`，`targetSdkVersion=36`）

## 日志

LSPosed 日志标签：`JM214`

- `INFO`：`Installed P.f v1.5`（Hook 安装成功）、`Patched <path>`（成功返回替换后的脚本）
- `WARN`：`Skipped unknown bundle`（目标资源不存在、长度或 SHA-256 不匹配，已跳过）、`Unsupported build or hook failure`（目标类/方法不匹配或 Hook 失败）
- `ERROR`：`Patch failed`（替换过程中出现异常）

## 限制

- 2.1.14 壳：仅匹配 APK 内固定路径 `assets/public/static/js/main.e04c375d.js`，原始字节数 `820457`，SHA-256 与硬编码值完全一致；其他版本或已改动包会自动跳过。
- 2.1.17 热更新支持`main.ebdc62f7.js`和`5169.36c6da72.chunk.js`，保留去广告、自动选线、跳过等待和自动点击年龄确认的功能。仅供已满 18 岁且同意自动确认的用户使用。
- 2.1.15 热更新：`Patch.loadHot(File)` 同时支持以下两个热更新脚本：
  - `/static/js/main.e24b45fb.js`，原始字节数 `850482`，SHA-256 为 `ccfdc9b5064bbc67230613bf006a7b704a0b9421ea26c9e1609b2cd95dc6d7c9`，与 `Patch.load` 共用同一套校验和 `patch` 规则。
  - `/static/js/5169.f3744612.chunk.js`，原始字节数 `43992`，SHA-256 为 `de3677b8dd70f718dfde9937a2e77adcda0e148b538347f757435d488c563329`，校验后执行 `patchRoute`：使用 `useRef` 为路由组件首个线路按钮添加一次自动点击，将点击后的 `o?n(2):n()` 改为 `n(2)`（跳过阶段 3 的 3 秒广告），并在精确唯一匹配到 Q 组件年龄确认按钮时为其添加 React `ref`，经 `queueMicrotask` 检查节点仍连接、未禁用且未设置 DOM 标记后仅调用一次原按钮 `.click()`（未匹配时保留 1.3 原能力，不修改另一 V 组件）。
- 依赖目标类与方法签名 `com.getcapacitor.P#f(WebResourceRequest)`，若上游混淆或结构变化会失效。
- 不修改原始 APK，也不处理绕过该本地服务的请求；所有特征串仅在唯一匹配时替换，失败则保持原样。

## 测试命令

在仓库根目录执行（需替换为你自己的 JMComic APK 路径）：

```powershell
javac -encoding UTF-8 -d jm214/build/test jm214/Patch.java jm214/TestPatch.java
java -cp jm214/build/test jm214.TestPatch "你的JMComic.apk" jm214/build/test/main.patched.js
# 可选：同时校验 2.1.15 热更新脚本并输出补丁结果
java -cp jm214/build/test jm214.TestPatch "你的JMComic.apk" jm214/build/test/main.patched.js "main.e24b45fb.js" jm214/build/test/main.hot.patched.js
node --check jm214/build/test/main.patched.js
```

`TestPatch` 会调用 `Patch.load`（传入第 3 个参数时还会调用 `Patch.loadHot`）并校验：返回结果非空且长度符合预期、目标特征已替换、无关/不完整/重复输入保持不变、二次执行幂等，最后输出补丁后的 JS（传入第 4 个参数时同时输出热更新补丁后的 JS）供 `node --check` 校验语法。

## 构建

使用 `jm214/build.ps1` 构建输出 `build/jm214.apk`，环境要求：

- JDK 21
- Android SDK 36
