# 笔耕 (BiGeng) — 小说写作统计插件

> 笔耕不辍，记录每一天的写作。

**笔耕**是一款 JetBrains IDE 插件（PyCharm / IntelliJ IDEA / WebStorm 等），为写小说的你实时统计每日字数，并用月历热力图、柱状图、统计卡片可视化你的写作进度。

A real-time novel writing word count tracker plugin for JetBrains IDEs (PyCharm, IntelliJ IDEA, WebStorm). Track daily writing progress with a calendar heatmap, bar charts, and statistics dashboards.

---

## 功能特性 / Features

- ⚡ **实时字数统计**：打字时即时记录，写字为正、删字为负，撤销也能正确反映。无需手动保存。
- 📅 **月历热力图**：像 GitHub 贡献图一样，一眼看清一个月里哪天写了、写多少；删字多的日子显示红色。
- 📊 **每日字数柱状图**：写字绿柱向上、删字红柱向下，当天净变化清晰可见。
- 🔢 **统计卡片**：本月净增、写作天数、连续天数、累计字数。
- 📖 **章节文件列表**：每个 `.md` / `.txt` 文件的字数统计。
- 🔒 **本地存储，注重隐私**：数据只存在你本机，不联网、不上传。
- 🌍 **跨平台、跨 IDE**：Windows / macOS / Linux；支持所有 2024.3+ 的 JetBrains IDE。

## 截图 / Screenshots

<!-- 建议在此处放 1-2 张看板截图：把图片文件放进仓库后，用 ![看板](路径) 引用 -->

## 安装 / Installation

**从插件市场安装**（若已发布）：`Settings → Plugins → Marketplace` 搜索「笔耕」。

**从磁盘安装**：
1. 到 [Releases](../../releases) 下载最新的 `bigeng-*.zip`（或从源码构建，见下）
2. `Settings → Plugins → ⚙ → Install Plugin from Disk...`
3. 选择 zip，重启 IDE
4. 右侧边栏出现「笔耕写作统计」窗口即可使用

## 快速上手 / Quick start

1. 用 PyCharm 打开你的小说工程，章节用 `.md` 文件（如 `第01章.md`）
2. 文件开头用 `# 章节标题` 写标题
3. 直接写——右侧看板数字会随着打字实时跳动，不用保存
4. 翻看热力图、柱状图，追踪每日写作量

字数口径：中文逐字计数、英文按单词、数字逐字、空白不计。详见 [使用说明.md](使用说明.md)。

## 数据统计原理

插件每 0.5 秒扫描一次打开的编辑器，按「当前字数 − 上次字数」计算净变化（可正可负）。数据保存在 `~/.novel-writer-stats/stats.json`，纯本地。

## 从源码构建 / Build from source

需要 JDK 21（可用 PyCharm 自带的 JBR）和 Gradle 9+：

```bash
./gradlew buildPlugin
```

产物在 `build/distributions/bigeng-*.zip`。Windows 用户可直接双击 `build.bat`。

## 许可证 / License

MIT

## 关键词 / Keywords

`pycharm plugin` `intellij plugin` `jetbrains plugin` `novel writing` `小说写作` `写作统计` `word count` `字数统计` `writing tracker` `日历热力图` `calendar heatmap` `daily words` `markdown writing` `写作进度` `writing progress`
