# 空间单词卡 WordSpace
[简体中文](README.md) · [繁體中文](README.zh-TW.md) · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

在 **PICO Space Pro** 上离线学英语。先看单词、听发音，想好中文释义再翻面。卡片会等你评级，SM-2 调度器根据评级安排下次复习。

![WordSpace 双面词卡与复习操作](store/poster-2560x1440.jpg)

## 学完第一张卡

1. 打开「空间单词卡」，选择四级核心 1,000 词、六级核心 800 词或日常高频 300 词。每日新词默认 20 个。界面可切换简体中文和英语。
2. 用系统离线语音听读，选「显示答案」或按 `Space` / `Enter`。每档评级都显示预计间隔。按 `1` 重来、`2` 困难、`3` 良好或 `4` 简单。`R` 重播，`Esc` 返回，误评可撤销。
3. 打开独立统计看板，再评一张卡，核对两窗计数与 18 周学习日历。同一张卡累计两次「重来」进入错词本，连续三次通过后移出。

## 导入带例句的词表

内置 2,100 张卡都没有例句。把下面的内容存成 UTF-8 CSV，从引导页选择「先导入我的词表」。检查前 10 行预览，确认只有一条有效记录，再建库翻面查看例句。

```csv
word,meaning,example
harbor,港口,The ship entered the harbor.
```

也支持 TSV、分号或竖线分隔文本、Anki Notes 纯文本（不含 APKG 和媒体）。单文件上限 5 MB、20,000 行。若预览乱码或错列，可改选 UTF-8、GBK 或分隔符。文件内重复项保留首条，已有词库重复项只提示。确认后总是新建词库。

「设置 → 数据与隐私」可导出学习数据 CSV 或进度 JSON。进度保存在应用私有目录，无需登录或联网。系统文件选择器决定读写位置。详见[隐私政策](PRIVACY.md)。

## 构建与真机检查

目标环境为 PICO OS 6 / Android 16、PICO Spatial SDK 6.3.4、`arm64-v8a`。准备 JDK 21（Vibe Lab 用 17）、Android SDK 35 和平台工具。第二条命令需连接已授权的头显。

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

应用包名为 `io.github.boulea7.wordspace`。发布包未签名。海报和[功能图](store/README.md)使用 JVM 渲染的 Compose 界面。注视捏合、手柄、键盘、离线语音及 [30 分钟稳定性测试](docs/SOAK_CHECKLIST.md) 仍待真机验证。

[贡献与 CI](CONTRIBUTING.md) · [设计细节、图集与验收记录](docs/WORDSPACE.md) · [规格](docs/SPEC.md) · [三分钟路演及问答](docs/ROADSHOW.md) · [反馈](https://github.com/Boulea7/wordspace-xr/issues)

## 代码、词库与商店字体

[Apache-2.0](LICENSE) · [ECDICT](https://github.com/skywind3000/ECDICT) (skywind3000 / Linwei, [MIT](third_party/ECDICT/LICENSE)) · [Noto Sans SC (OFL 1.1)](tools/fonts/NotoSansSC-OFL.txt)

[词库生成与署名](third_party/README.md) · [应用内法律文本](app/src/main/assets/legal/README.md)
