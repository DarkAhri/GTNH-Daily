# GTNH 日报 v1.0.0

为 GT New Horizons 玩家制作的非官方 Android 中文日报。每天汇总 Daily 构建日志和 GTNewHorizons 组织已合并的 PR，可选收录 Discord 特性前瞻。

支持 Android 8.0 及以上版本。v1.0.0 沿用原应用 ID 与签名，内部版本号 versionCode 为 5。覆盖安装可保留收藏、推送时间、通知开关和 Discord 配置。

<p>
  <img src="docs/images/dark.png" width="30%" alt="每日更新总览">
  <img src="docs/images/daily.png" width="30%" alt="Daily 构建日志">
  <img src="docs/images/discord.png" width="30%" alt="Discord 特性前瞻设置">
</p>

## 下载安装

进入仓库的 **Releases** 页面，在 **Assets** 中下载一个 APK。可用同页的 `SHA256SUMS.txt` 校验。更多信息见 [v1.0.0 发布说明](RELEASE.md)。

- 精简版 lite 适用于 ARM64 手机，安装包约 7.2 MiB。首次安装会询问是否下载约 108 MiB 的模型，也可之后从设置下载。已解压且完整的模型可继续使用。下载从 Hugging Face 获取，支持中断后重试并校验 SHA-256。未下载前可阅读原文、部分校订译文和术语对照。
- 通用版 full 带完整模型并支持 ARM64、ARMv7、x86 和 x86_64。适用于无法连接模型下载源的设备。两版功能与包名相同，选择其一即可。
- 联网仅用于读取 GitHub 公开日志，以及精简版在用户主动确认后下载模型。标题翻译在手机上进行。

## 一分钟读完日报

首页以最近 24 小时为范围，按修复、新增、优化、调整统计 GitHub 更新。点分类数字可筛选。「今日速览」按关注词、来源、类别和时间排序，最多选取三个不同仓库的标题。分类和摘要采用本机规则，可能存在误分。Discord 前瞻在速览中单独计数。

「推送设置 → 我的关注」可选常用模组和本机已见过的仓库。没有勾选表示接收全部。优先关键词支持中文、英文和 PR 编号，用逗号分隔。关键词命中的未订阅模组也会入选，但不能覆盖已关闭的来源。关键词提醒随日报送达。模组筛选不限制单独订阅的 Discord 频道。

点「按模组」切换到按时间阅读。可在日历查看已同步的日志，最多保存最近 30 天的 GitHub 记录。初次安装不会一次性补齐历史。搜索默认跨 30 天，选定日期后只搜当天。打开详情会自动标为已读，可改回未读。「全标已读」只影响当前筛选的全部匹配项。收藏独立保留。主题可选跟随系统、浅色或深色。

## 阅读和推送

- 「Daily 日志」从 [DreamAssemblerXXL](https://github.com/GTNewHorizons/DreamAssemblerXXL/tree/master/releases/changelogs/daily%20builds) 获取实际构建更新，按对应模组列出变更。首次读取最新一次构建，之后检查最近 12 次日志提交并增量补齐。优先从 GitHub 的 Daily 目录 Atom 订阅和对应提交的 .diff 读取完整日志，失败时尝试 GitHub REST API，正文另可回退至同一提交的原始文件。无需登录或填写令牌。
- 同步失败时保留本地内容，分开提示来源和失败原因。点击提示单独重试该来源。若最近 24 小时没有记录，可从 Daily 页查看上次缓存的构建。
- 「组织合并」按合并时间查询 [GTNewHorizons](https://github.com/GTNewHorizons) 各公开仓库的已合并 PR。改动可能尚未进入构建。首次获取过去 24 小时，之后最多回溯七天，单次上限 1000 条。主页及单次简报对同一 PR 优先显示构建记录。未合并的提案、普通 Issue 和百科编辑不会触发推送。
- 点条目可查看原始标题，再点「查看原文」打开 GitHub。标题以本地翻译为主，模组术语、代码标识符可能译错。点书签可将记录留在本机。
- 首页点「开启」并允许发送通知。右上角滑杆按钮可调整时间、单独选择 Daily 或已合并 PR，发送测试通知。默认每天按本机时间 09:00 推送一次。点击日报通知可查看本次简报。
- 初次简报统计最近 24 小时。后续保留一个重叠时段，并根据本地已推送记录去重。当 GitHub 只有部分来源更新成功时，先发当天简报，再以约 15 分钟间隔重试失败来源，最长约 3 小时，补齐后更新原通知。设备断网、系统后台限制、GitHub 限流、无可用空间和翻译耗时可能导致延迟或缺失。若强制停止应用，需重新打开。未获得任何来源数据时不会发送空的成功通知。

## Discord

关注 [GTNH #upcoming-features](https://discord.com/channels/181078474394566657/295669878222880769)。在 Discord 官方安卓客户端将该频道设为「所有消息」，并打开手机推送。在日报的 Discord 标签下点击「纳入每日简报」，决定是否授予系统通知使用权。

Android 通知使用权允许读取其他应用的通知。该功能默认关闭。应用会先核对包名 com.discord，再根据通知中的频道 ID 或服务器及频道名称筛选。只在本机存储最近 60 条匹配的摘要和手动收藏。内容不会送往翻译服务。通知合并、隐藏预览或手机未接收推送时可能漏收。相同正文在 24 小时内去重，不会补抓频道历史。

在 Discord 分类关闭订阅后，可在系统撤销权限。用「清除频道记录」可清除本地记录和对应收藏。不授权时仍可阅读 GitHub 与打开频道。

## 本地翻译与第三方资源

英译中采用 Helsinki-NLP OPUS-MT 和 Xenova 的 ONNX 量化权重，在设备本机处理。内置 80 条中英术语对照及部分人工校订的标题。没有命中时才运行本地模型。模型首次启用时需要额外约 110 MiB 的存储空间，运行后缓存结果。应用向 GitHub 请求公开日志，不需要 GitHub 密钥。GitHub 会接收常规网络请求信息。

- [组织头像](https://avatars.githubusercontent.com/u/12788076?v=4) 由 GTNewHorizons 发布，本应用由社区成员独立开发，供个人使用，未经 GTNH 官方背书。
- [OPUS-MT en-zh](https://huggingface.co/Helsinki-NLP/opus-mt-en-zh) 与 [ONNX 版本](https://huggingface.co/Xenova/opus-mt-en-zh/tree/046f55aec303cdee3e0318604406d4df20f1e8ea)。
- [ONNX Runtime Android 1.22.0](https://github.com/microsoft/onnxruntime) 随源码以 ort.aar 提供。授权及第三方声明见 app/src/main/assets。

- [OPUS-MT 模型许可证](app/src/main/assets/Apache-2.0.txt) 及[第三方资源说明](app/src/main/assets/CREDITS.txt)。

## 构建

包含 Java 源码、图标、翻译权重与 Android 运行库。未附签名私钥。自行签名时请使用自己的开发包名，或另用测试设备。不同签名无法覆盖已安装的同包名应用。

使用 JDK 17、Gradle 8.9、Android SDK Platform 35 和 Build Tools 35.0.0，在项目目录执行以下命令。

```sh
gradle :app:assembleLiteDebug :app:assembleFullDebug
```

也可在 Linux 上使用 Bash、JDK 17 或 21、zip、unzip 和相同 Android SDK。设置 ANDROID_HOME、KEYSTORE（自有签名库的绝对路径）、KS_PASS（签名库密码，密钥密码与其相同），再执行以下命令。

```sh
FLAVOR=lite bash build-apk.sh
# 或使用 FLAVOR=full bash build-apk.sh 构建通用版。
```

输出位于 build/manual/GTNH-Daily.apk。

## 测试

FeedTest.java 测试主备路径切换、截断检测、限流提示、缓存去重、真实日志接口、序列化、来源筛选、频道匹配及推送时区逻辑。需联网，并将 org.json 的 json-20240303.jar 放入项目根目录。

```sh
src=app/src/main/java/dev/ahri/gtnhdaily
mkdir -p build/test
javac -encoding UTF-8 -cp json-20240303.jar -d build/test "$src/Feed.java" "$src/DiscordFilter.java" FeedTest.java
java -cp build/test:json-20240303.jar dev.ahri.gtnhdaily.FeedTest
```
