# 老师播客 CLI/API 接口文档

包名：`com.hokwaicheng.teacherpodcast`。三类接口：深链（deep link）、
播放控制广播（broadcast）、电脑端伴随 CLI `cli/podctl.py`。
所有接口被叫才动，不常驻、不轮询，不影响 App 速度。

## 1. 深链 teacherpod://

用途：从浏览器、其他 App 或 adb 打开老师播客并执行动作。

| 深链 | 参数 | 作用 | 返回 |
|---|---|---|---|
| `teacherpod://play?episode=<期数ID>` | episode：期数 ID（`<节目RSS>\|<guid>`，B站为 `bilibili://user/<uid>\|https://www.bilibili.com/video/<bvid>`） | 打开播放器并播放该期（自动带同节目队列连播） | 无（界面跳转）；ID 不存在则只打开播放器页 |
| `teacherpod://subscribe?rss=<地址>` | rss：RSS 地址 / B站 UP主主页链接或 UID / 喜马拉雅专辑链接（需 URL 编码） | 抓取验证后订阅并打开该节目 | 无；抓取失败留在原页（节目页有错误提示） |
| `teacherpod://search?q=<关键词>` | q：节目名关键词（需 URL 编码） | 打开节目页并搜节目名（播客+喜马拉雅） | 无；结果显示在节目页顶部 |

示例（adb）：

```bash
adb shell am start -a android.intent.action.VIEW \
  -d 'teacherpod://search?q=%E5%8D%8A%E6%8B%BF%E9%93%81' com.hokwaicheng.teacherpodcast

adb shell am start -a android.intent.action.VIEW \
  -d 'teacherpod://subscribe?rss=https%3A%2F%2Fproxy.wavpub.com%2Fcaffebreve.xml' \
  com.hokwaicheng.teacherpodcast

# B站 UP主（小约翰可汗 UID 23947287）
adb shell am start -a android.intent.action.VIEW \
  -d 'teacherpod://subscribe?rss=23947287' com.hokwaicheng.teacherpodcast
```

验收：逐条执行上面命令，分别看到搜索结果、半拿铁订阅成功并打开期数列表、
小约翰可汗订阅成功（B站源可能不稳定，失败时节目页显示错误可重试）。

## 2. 播放控制广播

用途：adb / 自动化工具控制播放，不打开界面。

| 广播 action | 参数（extras） | 作用 |
|---|---|---|
| `com.hokwaicheng.teacherpodcast.PLAY` | 无 | 播放；无当前期时续播最近一期 |
| `…PAUSE` | 无 | 暂停 |
| `…TOGGLE` | 无 | 播放/暂停切换 |
| `…NEXT` | 无 | 下一期（队列连播） |
| `…PREV` | 无 | 上一期 |
| `…SEEK` | `--el ms <毫秒>` | 跳到指定位置 |
| `…SPEED` | `--ef speed <倍速>` | 设置倍速，如 1.5 |
| `…SLEEP` | `--ei minutes <分钟>` | 定时关闭，0 为取消 |
| `…SEARCH` | `--es q <关键词>` | 打开节目页搜节目名 |
| `…SUBSCRIBE` | `--es rss <地址>` | 订阅（同深链 subscribe 的地址规则） |
| `…PLAY_EPISODE` | `--es episode <期数ID>` | 播放指定期 |

示例：

```bash
adb shell am broadcast -a com.hokwaicheng.teacherpodcast.PAUSE
adb shell am broadcast -a com.hokwaicheng.teacherpodcast.NEXT
adb shell am broadcast -a com.hokwaicheng.teacherpodcast.SEEK --el ms 600000
adb shell am broadcast -a com.hokwaicheng.teacherpodcast.SPEED --ef speed 1.5
adb shell am broadcast -a com.hokwaicheng.teacherpodcast.SLEEP --ei minutes 30
```

返回值：广播无返回值，以播放状态变化为准（通知栏/锁屏同步）。
验收：播放中逐条执行，暂停、切下一期、跳到 10 分钟、1.5 倍速、
定时 30 分钟后停，逐项符合。

## 3. 电脑端 CLI：cli/podctl.py

用途：在电脑上管理订阅 OPML、搜节目、通过 adb 驱动手机 App。
仅用 Python 标准库。订阅文件默认 `cli/subscriptions.opml`，
可用 `--opml <路径>` 指定。

| 命令 | 参数 | 作用 | 返回 |
|---|---|---|---|
| `podctl.py list` | 无 | 列出 OPML 订阅 | 打印序号/节目名/地址，退出码 0 |
| `podctl.py add <地址>` | RSS / B站链接或 UID / 喜马拉雅专辑链接；`--title 名字` | 添加到 OPML | 打印添加结果；重复添加提示已存在 |
| `podctl.py add --search <节目名>` | 节目名 | iTunes 搜播客并添加第一条 | 打印候选列表与添加结果；没搜到退出码 1 |
| `podctl.py add --bilibili <UID>` | UP主 UID | 添加 B站订阅 | 同上 |
| `podctl.py add --ximalaya <专辑ID>` | 专辑 ID | 添加喜马拉雅订阅 | 同上 |
| `podctl.py export <文件>` | 目标 OPML 路径 | 导出订阅备份 | 打印导出个数 |
| `podctl.py import <文件>` | OPML 路径；`--adb` | 导入：默认打印 adb 订阅命令，加 `--adb` 直接在手机逐个订阅 | 打印命令或执行结果 |
| `podctl.py play\|pause\|toggle\|next\|prev` | 无 | 广播控制手机播放 | adb 退出码 |
| `podctl.py search <节目名>` | 节目名 | 在手机 App 打开搜名 | adb 退出码 |

示例：

```bash
python3 cli/podctl.py add --search 半拿铁
python3 cli/podctl.py add --bilibili 23947287 --title 小约翰可汗
python3 cli/podctl.py list
python3 cli/podctl.py export ~/backup.opml
python3 cli/podctl.py import ~/backup.opml --adb
python3 cli/podctl.py next
```

验收：依次执行 add/list/export/import（不加 --adb 先看命令），
OPML 内容与列表一致；手机连 adb 时 import --adb 后 App 节目页出现对应订阅。

## 4. 数据与源说明

- 订阅地址归一化：纯数字或 `space.bilibili.com/<uid>` → `bilibili://user/<uid>`；
  `ximalaya.com/album/<id>` → `https://www.ximalaya.com/album/<id>.xml`；
  http 地址自动升 https。
- B站源：列表经 RSSHub 公开实例轮换（官方 arc/search 未登录风控 -352/412），
  约 30 期最新视频；音频经 pagelist+playurl 解析 qn=16 mp4 流，
  流量大于播客 mp3。源可能不稳定，失败可重试。
- 喜马拉雅源：专辑 RSS 的 enclosure 为免费可公开播放集；
  付费/VIP 内容不绕过，付费专辑只播免费集。
- 进度、收藏、历史、下载状态存手机本地 Room 数据库；
  下载文件在应用私有目录 `files/downloads/`。

## 5. v0.3.2 新增

- 热门数据：`android/app/src/main/assets/hot_views.json` 为预生成
  YouTube 观看数（中廣流行網播放列表，按日期+标题匹配 RSS 期数，
  2026-12-31 匹配 782/787）。刷新：`cli/update_hot.py`（文件头有命令），
  随版本更新打包，App 内不直连 YouTube。
- 备份：App「我的-备份与笔记」可导出/导入完整 JSON（订阅、进度、
  收藏、时间戳笔记）与 OPML（仅订阅）；时间戳笔记可分享为文本。
- 听感设置（跳过空白/人声加强）与每节目倍速、跳片头片尾存本地，
  暂无广播接口；播放控制广播不变。
