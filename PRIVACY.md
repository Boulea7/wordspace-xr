# 隐私政策 · Privacy Policy

**应用**：空间单词卡 WordSpace（包名 `io.github.boulea7.wordspace`，版本 1.0）
**生效日期**：2026-12-04
**许可**：应用代码 Apache License 2.0，开源仓库 <https://github.com/Boulea7/wordspace-xr>

空间单词卡是一款**完全离线**的 PICO 空间背词应用。本政策用直白的方式说明我们如何处理数据。

## 1. 我们不收集任何个人信息

- 没有账号、没有登录、没有手机号/邮箱注册。
- 不包含统计 SDK、广告 SDK、崩溃上报或任何数据分析组件。
- 应用源码中没有网络请求代码（无 HTTP 客户端、无 Socket、无 WebView 网络加载）。
- `app/src/main/AndroidManifest.xml` 不声明任何 `<uses-permission>`；对 debug 与 release APK 的权限核验显示，合并后的 Manifest 仅含 AndroidX 自动生成的 `io.github.boulea7.wordspace.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（应用内部组件使用的签名级权限），**没有 `INTERNET` 权限**。应用在系统层面即无法访问网络。

## 2. 学习数据只保存在你的设备上

- 词库选择、学习进度、SM-2 调度状态、评级记录、错词本、统计与设置等全部数据，只写入应用私有目录：
  `filesDir/wordspace/wordspace.json`。
- 该目录仅本应用可访问；卸载应用时数据随之删除。
- `AndroidManifest.xml` 设置 `android:allowBackup="false"`，系统备份不会包含这些数据。
- 写入采用「临时文件 + fsync + 原子 rename」，并保留 `wordspace.json.bak` 备份与损坏隔离/恢复逻辑，避免数据丢失。
- 你可以随时在应用内 **设置 → 数据与隐私 → 清空全部数据** 删除全部本地数据，应用会回到首启引导状态。

## 3. 导入的词表文件

- 导入功能通过 Android 系统文件选择器（Storage Access Framework，`ACTION_OPEN_DOCUMENT`）工作。
- 应用只读取你在选择器中**当场选定的那一个文件**（CSV/TSV/分号/竖线分隔文本或 Anki Notes 纯文本），用于在本机解析与预览。
- 应用不申请存储权限，不扫描或列举你的文件，不向任何位置上传文件内容，也不保留对该文件的持久访问授权。

## 4. 发音（TTS）

- 单词与例句发音调用 Android 系统的 `TextToSpeech` 引擎，语音由设备上已安装的系统 TTS 引擎提供。
- WordSpace 自身不内置语音数据、不发起网络请求。若你设备上的系统 TTS 引擎配置为使用在线语音，相关网络行为由该系统引擎及其提供方的隐私政策约束。

## 5. 第三方共享与开源数据

- 我们不向任何第三方共享、出售或出租你的数据——因为不存在任何数据离开设备的通道。
- 随 APK 分发的 2100 张内置词卡由开源词典数据库 [ECDICT](https://github.com/skywind3000/ECDICT)（MIT License，作者 skywind3000 / Linwei）派生，数据在本地打包，不涉及任何用户数据。
- 应用以 Apache License 2.0 开源，任何人都可以审计上述声明对应的源码。

## 6. 未成年人保护

- 本应用是通用语言学习工具，没有社区、聊天、UGC 公开发布、账号或支付功能，不针对未成年人收集任何信息。
- 内置内容为考试词表与日常词汇，不含不适宜内容。

## 7. 你的权利

| 权利 | 在本应用中的实现方式 |
| --- | --- |
| 查询 | 所有学习数据均可在「词库」「错词本」「统计」页面直接查看 |
| 更正 | 可在词库详情中重置单卡/词库进度，或重新导入词表 |
| 删除 | 「设置 → 数据与隐私 → 清空全部数据」，或直接卸载应用 |
| 撤回同意 | 本应用不申请运行时权限、无账号授权，无需撤回；删除应用即移除全部数据 |
| 投诉与联系 | 通过 GitHub Issues 反馈：<https://github.com/Boulea7/wordspace-xr/issues> |

联系渠道为公开的 GitHub Issues。我们不会要求你提供真实姓名、手机号、邮箱或身份证件；提交 Issue 时也请勿附上个人敏感信息。

## 8. 政策更新

本政策的更新会记录在仓库的提交历史与本文件中；应用内「关于」面板展示的开源许可与仓库地址与本政策保持一致。

---

# English summary

WordSpace is a fully offline, open-source (Apache-2.0) spatial vocabulary trainer for PICO headsets. It has no account, no analytics or ads SDK, and no networking code. Its manifest declares no `uses-permission`; the merged APK contains no `INTERNET` permission (only the AndroidX auto-generated `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`). All learning data lives in the app-private `filesDir/wordspace/wordspace.json` with atomic writes and a `.bak` backup; `allowBackup="false"`; **Settings → Data & privacy → Erase all data** deletes everything. CSV/TSV/Anki import reads only the single file the user picks through the system file picker. Pronunciation uses the system TextToSpeech engine. Bundled decks are derived from ECDICT (MIT). No data is shared with any third party. Questions: <https://github.com/Boulea7/wordspace-xr/issues>.
