# 第三方数据与许可（third_party）

WordSpace 是零权限、纯离线应用；内置词库数据与字体均来自许可清晰的第三方项目，
法律文本随应用打包在 `app/src/main/assets/legal/`，并在「设置 → 关于 →
开源许可 · 隐私 · 署名」面板（`LegalScreen`）中可只读查看。

## ECDICT 词库数据（MIT）

- 来源：[skywind3000/ECDICT](https://github.com/skywind3000/ECDICT)，
  MIT License，`Copyright (c) 2025 Linwei`；许可证全文见
  [`ECDICT/LICENSE`](ECDICT/LICENSE)，应用内副本为
  `app/src/main/assets/legal/ecdict-mit.txt`。
- 本仓不直接提交 ECDICT 的 `ecdict.csv` 原始大表；内置三个 TSV 词库由
  [`tools/build_decks.py`](../tools/build_decks.py) 从 `ecdict.csv`
  （UTF-8，13 列）生成到 `app/src/main/assets/decks/`，并由
  `app/src/main/assets/decks/index.json` 登记。生成脚本的 docstring 与
  本文件共同记录选取与清洗规则。

### 词库选取（2026-12-04 生成口径）

| deck id | 文件 | 条数（TSV 数据行） | 选取规则 |
| --- | --- | --- | --- |
| `cet4-core` | `cet4-core.tsv` | 1000（`wc -l` 1001 含表头） | ECDICT `tag` 含 `cet4` |
| `cet6-core` | `cet6-core.tsv` | 800（`wc -l` 801） | `tag` 含 `cet6` 且不含 `cet4` |
| `daily-300` | `daily-300.tsv` | 300（`wc -l` 301） | 无标签过滤，按词频排名取最常用 |

候选统一按 ECDICT 频率排序键选取：`frq`（词频排名，已知升序、缺失排后）→
`bnc`（BNC 排名，同上）→ 单词字典序作为确定性平局打破；达到各 deck `limit`
即止。CI 的 `deck-assets` job 会 `py_compile tools/build_decks.py` 并校验
三个 TSV 数据行数与 `index.json` 的 `count` 一致（1000/800/300）。

### 释义与词形清洗规则

- 词头只接受 `^[A-Za-z][A-Za-z''’\-]*$`：首字符为字母，内部允许撇号
  （don't）与连字符（well-known）；含空白、数字、点号或其他标点的多词
  名称、缩写、字母数字代码一律拒绝；`Mr/Mrs/Dr/Inc/Ltd` 等头衔缩写与
  `n't` 裸附着形式拒绝。
- 音标字段去除 C0/DEL 控制字符与首尾空白，修复少量整字段被引号/逗号包裹的
  脏数据（如 `",pælis'tiniәn"`）。
- 释义解析 ECDICT 翻译列：按字面 `\n`/`\r`/`\t` 与真实换行/制表/CR 拆分；
  每行的词性前缀（`n.`/`v.`/`a.`/`ad.`/`vt.`/`prep.` 等）经 `POS_MAP`
  归一为应用内展示的词性（`a → adj`、`ad → adv` 等）。
- 义项按逗号/分号切分并尊重括号深度（`使(马,鹰等)戴头罩` 保持一个义项）；
  每个义项片段 ≤ 16 字符、每条释义最多 3 个义项、整段 meaning ≤ 40 字符；
  去重后通用义项优先，`[计]`/`[经]`/`[医]` 等领域标签义项作为低优先级兜底。
- 纯专有名词条目（人名/地名/机构/品牌/神话等括号标签且无普通词性义项）丢弃；
  同时是普通词汇的专名（如 German）保留。
- TSV 表头固定为 `word⇥phonetic⇥pos⇥meaning⇥example`；ECDICT 不提供
  例句，`example` 列按脚本约定全部留空，绝不编造例句。

## Noto Sans SC 字体（SIL OFL 1.1）

- 字体文件 `tools/fonts/NotoSansSC-VF.ttf`（Noto Sans SC 可变字体）用于
  商店图与截图管线的中文渲染；许可证全文见
  [`tools/fonts/NotoSansSC-OFL.txt`](../tools/fonts/NotoSansSC-OFL.txt)
  （SIL Open Font License 1.1），应用内副本为
  `app/src/main/assets/legal/noto-ofl.txt`。

## WordSpace 自身许可与隐私文本

- 应用代码：Apache License 2.0，全文见仓库根 [`LICENSE`](../LICENSE)，
  应用内副本 `app/src/main/assets/legal/apache-2.0.txt`。
- 隐私政策：[`PRIVACY.md`](../PRIVACY.md)（零权限、纯离线、不联网、不收集
  数据），应用内副本 `app/src/main/assets/legal/privacy.md`。
- 四份法律文本的 doc id → 源路径 → 许可证 → 复制日期（2026-12-04）→
  SHA-256 清单见 [`app/src/main/assets/legal/README.md`](../app/src/main/assets/legal/README.md)；
  `LegalAssetsTest` 校验文件存在、关键标记与 `LegalDocs` 映射一一对应。
