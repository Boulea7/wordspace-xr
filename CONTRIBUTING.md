# 参与 WordSpace 开发

[项目首页](README.md) · [交互规格](docs/SPEC.md) · [Spatial API 笔记](docs/dev/SPATIAL_API_NOTES.md) · [CI 配置](.github/workflows/ci.yml)

## 从改动对应的入口开始

| 范围 | 入口 | 建议核对 |
| --- | --- | --- |
| 双窗口与学习会话 | [LaunchActivity](app/src/main/kotlin/io/github/boulea7/wordspace/platform/LaunchActivity.kt)、[StudyController](app/src/main/kotlin/io/github/boulea7/wordspace/state/StudyController.kt) | 评级、撤销、重开统计窗后，两窗数字一致 |
| 调度与导入 | [core](app/src/main/kotlin/io/github/boulea7/wordspace/core)、[核心测试](app/src/test/kotlin/io/github/boulea7/wordspace/core) | 给边界输入补回归用例，例如空释义、重复词、含引号的 CSV |
| 界面文案 | [WordSpaceStrings.kt](app/src/main/kotlin/io/github/boulea7/wordspace/i18n/WordSpaceStrings.kt) | 简中与英文同步，在大字号和减少动效下检查翻面与评级 |
| 内置词库 | [来源与生成规则](third_party/README.md)、[索引](app/src/main/assets/decks/index.json) | TSV 表头、行数、索引与 CI 预期一致，保留来源与许可 |

## 在仓库根目录验证

对齐 CI 时使用 JDK 21、Android SDK 35、Build Tools 35.0.0、Node.js 22 和 Python 3.12。设置 `JAVA_HOME`、`ANDROID_HOME`，本机 SDK 路径可写在未跟踪的 `local.properties`。

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease
node tools/spatial-lint/cli.mjs --strict --ignore tools/spatial-lint/test .
python3 -I -m py_compile tools/build_decks.py
git diff --check
```

测试报告在 `app/build/test-results/testDebugUnitTest/`，未签名 APK 在 `app/build/outputs/apk/release/`。Python 命令只检查语法，词库改动还应执行 [CI 的 deck-assets 检查](.github/workflows/ci.yml)。普通截图测试写入 `app/build/store-screens/`。仅在更新[商店素材](store/README.md)时运行 `./gradlew :app:recordStoreScreens`，它会改写受版本控制的截图。

## 提交 PR

说明复现步骤、改动前后行为和实际执行的检查。涉及空间输入或多窗口时，写明头显型号、系统版本与输入方式，区分 JVM 模拟、真机结果和未测项。长会话按[稳定性清单](docs/SOAK_CHECKLIST.md)记录。请用示例词表复现问题，避免上传个人学习记录、私有路径和签名材料。

文档变更请同步五种语言的使用步骤与限制，检查导航和图片相对路径。应用代码遵循 [Apache-2.0](LICENSE)，第三方数据和字体见[许可台账](app/src/main/assets/legal/README.md)。
