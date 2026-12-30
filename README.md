# 老师播客（teacher-podcast-app）

原生 Android 播客播放器：Kotlin + Jetpack Compose，多节目 RSS 订阅，
息屏播放、进度续播、深浅双皮肤大字界面。预置中广
《欸！我說到哪裡了？》（787 期），其他节目可粘 RSS 地址添加。

当前版本 v0.2.0（可用版）：

- 预置节目全部期数，Room 本地缓存，打开秒显、后台刷新
- 期数列表虚拟滚动 + 按标题搜嘉宾（如「朱延平」）
- Media3 前台服务播放：息屏继续、锁屏/通知栏/耳机线控、
  快进 30 秒 / 后退 15 秒、进度拖动、倍速 1x/1.25x/1.5x/2x、定时关闭
- 每期进度本地保存，杀 App 重开续播；首页继续收听整卡点播
- 深色（深绿夜色）/ 浅色（账本米纸）/ 跟随系统三档外观
- 粘 RSS 地址添加订阅；收藏、已听标记
- 深链入口 `teacherpod://play|subscribe|search`（完整 CLI/API 在票7）

- 规格：[规格.md](规格.md)
- 小票：[小票.md](小票.md)
- CLI/API 接口文档：`docs/CLI-API.md`（票7 交付）

## 构建

本地无 SDK 时走 GitHub Actions：push 到 main 自动构建 debug APK 并上传
artifact；打 `v*` tag 时发 Release 附 APK。工程在 `android/`，
Gradle 9.9.2 / AGP 9.5.2 / Kotlin 2.4.21 / Compose BOM 2026.11.01，
minSdk 26、targetSdk 36、compileSdk 37.1。

签名密钥不进仓库；release 签名在票8 接入。
