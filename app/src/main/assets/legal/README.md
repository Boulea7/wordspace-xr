# 应用内法律文本（`app/src/main/assets/legal/`）

本目录是「设置 → 关于 → 开源许可 · 隐私 · 署名」面板（`LegalScreen`）的只读文本资产，
由仓库根的权威法律文件复制而来，应用运行时通过 `AssetManager` 读取，不涉及网络。

复制日期：2026-12-04。SHA-256 为复制后本目录文件的 `shasum -a 256` 实测值。

| doc id | 本目录文件 | 源路径（仓库内） | 许可证 | SHA-256 |
| --- | --- | --- | --- | --- |
| `apache` | `apache-2.0.txt` | `LICENSE` | Apache License 2.0（WordSpace 应用代码） | `5d200e8dbce5ca19e9e56d55373940bf90854fba5eca3d4e458a826a19fa031e` |
| `ecdict` | `ecdict-mit.txt` | `third_party/ECDICT/LICENSE` | MIT License（ECDICT 词库数据，Copyright (c) 2025 Linwei） | `f8552dd246f61a4e064569eae6194a01c6b3d63b03bf27c6ca863593c549ed0f` |
| `noto` | `noto-ofl.txt` | `tools/fonts/NotoSansSC-OFL.txt` | SIL Open Font License 1.1（Noto Sans SC 字体） | `1c05c68c34f9708415aada51f17e1b0092d2cea709bf4a94cd38114f9e73d7d9` |
| `privacy` | `privacy.md` | `PRIVACY.md` | 项目隐私政策（零权限、纯离线、无网络） | `dfb18353e567f00062931896fadbb02100db120f7ee53d4a7124de0df991243f` |

说明：

- 这些文件是法律文本的静态副本；若上游源文件更新，需重新复制并更新本表 SHA-256。
- `LegalDocs.DOCS`（`app/src/main/kotlin/io/github/boulea7/wordspace/ui/LegalScreen.kt`）
  中的 id / assetPath 与本表一一对应，`LegalAssetsTest` 会校验文件存在、关键标记与映射。
- 应用 `AndroidManifest.xml` 不申请任何权限（含 `INTERNET`）；面板内「在 GitHub 查看源代码」
  按钮通过系统浏览器打开仓库 URL，联网行为发生在浏览器侧，不属于本应用。
