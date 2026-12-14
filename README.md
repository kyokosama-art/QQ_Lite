# QQLite Runtime

LSPosed 模块：QQ 界面精简 / 防撤回 / 悬浮胶囊底栏。

## 构建

GitHub Actions 在 push 到 `main`、打 `v*` tag 或手动触发时自动构建 debug APK：

- 产物：`qqlite-runtime-apk` artifact
- 打 `v*` tag 时自动创建 Release 并附上 APK

## 本地构建

需要 JDK 17 与 Android SDK（compileSdk 36）：

```bash
./gradlew :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

## 功能

| 开关 | 说明 |
|---|---|
| 隐藏频道 / 短视频 Tab | 隐藏主界面指定标签 |
| 拦截开屏广告 | 开屏视图加载后隐藏 |
| 拦截横幅广告 | 尚未实现 |
| 屏蔽气泡 / 头像挂件特效 | 置空相关返回值 |
| 消息防撤回 | 丢弃撤回推送并插入本地灰条 |
| 悬浮胶囊底栏 | 底栏边距与背景重绘 |
| 液态玻璃材质 | 需同时开启悬浮底栏 |

> 实验性功能，需真机验证。

## 入口

KSP 自动生成 `assets/xposed_init`，入口类为 `io.qqlite.runtime.HookEntry_YukiHookXposedInit`。
CI 会在构建前预创建占位文件以规避 AGP assets 合并时序问题，并在构建后校验入口。
