# 老师播客（teacher-podcast-app）

原生 Android 播客播放器：Kotlin + Jetpack Compose，多节目 RSS 订阅，
息屏播放、队列连播、进度续播、深色大字界面。预置中广
《欸！我說到哪裡了？》，其他节目可搜名或粘 RSS 添加。

- 规格：[规格.md](规格.md)
- 小票：[小票.md](小票.md)
- CLI/API 接口文档：`docs/CLI-API.md`（票7 交付；深链 `teacherpod://` 入口已在骨架留位）

## 构建

本地无 SDK 时走 GitHub Actions：push 到 main 自动构建 debug APK 并上传
artifact；打 `v*` tag 时发 Release 附 APK。工程在 `android/`，
Gradle 9.9.2 / AGP 9.5.2 / Kotlin 2.4.21 / Compose BOM 2026.11.01，
minSdk 26、targetSdk 36、compileSdk 37.1。

签名密钥不进仓库；release 签名在票8 接入。
