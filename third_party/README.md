# 第三方数据声明：ECDICT（WordSpace 内置词库）

WordSpace（空间单词卡，`io.github.boulea7.wordspace`）的三个内置词库由开源词典数据库
[ECDICT](https://github.com/skywind3000/ECDICT)（作者 skywind3000 / Linwei，MIT License）
的 `ecdict.csv` 经本仓库脚本 `tools/build_decks.py` 筛选、清洗后生成。ECDICT 是英文→中文
双解词典数据库，按考试大纲标签（zk/gk/cet4/cet6/ky/toefl/ielts/gre 等）和语料库词频
（`frq` 当代语料库词频序、`bnc` 英国国家语料库词频序）标注词条。

## 1. 取用的源文件与许可

| 项目 | 内容 |
| --- | --- |
| 上游仓库 | https://github.com/skywind3000/ECDICT |
| 许可证 | MIT License（Copyright (c) 2025 Linwei） |
| 许可证全文 | [`third_party/ECDICT/LICENSE`](ECDICT/LICENSE)（从上游仓库 `LICENSE` 原样复制，SHA-256 `f8552dd246f61a4e064569eae6194a01c6b3d63b03bf27c6ca863593c549ed0f`） |
| 源数据文件 | `ecdict.csv`（UTF-8，13 列：`word,phonetic,definition,translation,pos,collins,oxford,tag,bnc,frq,exchange,detail,audio`） |
| 下载地址 | `https://raw.githubusercontent.com/skywind3000/ECDICT/master/ecdict.csv` |
| 上游版本 | master 分支提交 `39cfb9672c0906b63569e0453c2e6abfb9ab182a`（2026-11-02，Merge PR #149） |
| 文件大小 | 66,009,548 字节；共 770,611 条词条 |
| SHA-256 | `d1ecbdf9ee2b920afb6f430ca6b6bb9f559588cf0dff86e04bd255f9390843cc` |
| 下载日期 | 2026-12-04（本机） |

只取用了 `ecdict.csv` 这一份数据文件；没有复制 ECDICT 的任何代码（`dictutils.py`、
`stardict.py` 等）。下载内容按不可信数据处理：下载到独立临时目录
`/tmp/claude-takeover/untrusted.XXXX/`，处理脚本写在仓库 `tools/` 下，并用
`python3 -I`（隔离模式，不读取用户 site-packages / PYTHONPATH）运行。

MIT 许可证要求在副本或实质性部分中保留版权与许可声明；完整 MIT 文本已随本仓库放在
`third_party/ECDICT/LICENSE`，生成的 `index.json` 中每个词库的 `source` 字段均为
`"ECDICT (MIT)"`。WordSpace 应用本身以 Apache-2.0 发布；词库数据的版权与许可仍归
ECDICT 作者所有并适用 MIT。

## 2. 生成的词库

输出目录：`app/src/main/assets/decks/`

| 文件 | 词库 id | 标题 | 行数（不含表头） | 字节数 | 选取规则 |
| --- | --- | --- | --- | --- | --- |
| `cet4-core.tsv` | `cet4-core` | CET-4 核心词 / CET-4 Core | 1000 | 47,373 | `tag` 含 `cet4` 词元 |
| `cet6-core.tsv` | `cet6-core` | CET-6 核心词 / CET-6 Core | 800 | 40,942 | `tag` 含 `cet6` 且不含 `cet4` |
| `daily-300.tsv` | `daily-300` | 日常高频 300 词 / Daily High-Frequency 300 | 300 | 12,269 | 不限标签，全库按词频取最前 300 |
| `index.json` | — | 词库清单 | 3 条 | 542 | 元数据：id/title_zh/title_en/file/count/source |

三个 TSV 的表头严格为（Tab 分隔）：

```text
word	phonetic	pos	meaning	example
```

- `word`：ECDICT  headword 原样保留大小写（如 `I`、`German`、`Christmas`、`CORE`）。
- `phonetic`：ECDICT `phonetic` 字段（以英式音标为主的 IPA 风格记法），仅做空白与
  少量脏字符修复，不做音标转写。
- `pos`：从 `translation` 每行开头的词性前缀提取的第一个规范词性
  （`n.`→`n`、`a.`→`adj`、`adv./ad.`→`adv`、`vt.`/`vi.`/`v.` 保留、
  `prep.`/`conj.`/`pron.`/`num.`/`art.`/`int.`/`aux.` 等）。ECDICT CSV 的
  `pos` 列在本文件中全部为空，因此词性只能来自释义前缀；极少数只有领域方括号
  释义、没有词性前缀的词条（如 `internet`、`funding`）`pos` 留空，不臆造词性。
- `meaning`：清洗后的简短中文释义（规则见下），最多 3 个义项，以全角 `；` 连接，
  总长不超过 40 个字符。
- `example`：**全部为空**。ECDICT 的 CSV 不包含例句（`detail`/`audio` 字段是
  占位内容，全库仅 1 行 `detail` 为占位空串）。按任务要求不编造例句；应用侧的
  例句能力如需要应另接授权数据源。

词库间重叠（按小写词形统计）：`cet4-core` 与 `cet6-core` 为 0（后者显式排除 cet4）；
`cet4-core` 与 `daily-300` 重叠 33 个高频基础词（频率排序的自然结果，例如
`state`、`might`、`part`）；`cet6-core` 与 `daily-300` 重叠 0。各文件内部均无重复
词（精确与大小写不敏感两种检查）。

## 3. 复现方法

只依赖 Python 3 标准库（开发机为 Python 3.13）。把 ECDICT 的 `ecdict.csv` 放到任意
位置后运行：

```sh
python3 -I tools/build_decks.py /path/to/ecdict.csv
# 可选第二个参数指定输出目录（默认写入本仓库 app/src/main/assets/decks）：
python3 -I tools/build_decks.py /path/to/ecdict.csv /tmp/some/out_dir
```

脚本会依次完成：读取 CSV → 按词库规则筛选 → 清洗释义 → 写三个 TSV 与 `index.json`
→ 回读校验（表头、每行 5 列、UTF-8、无重复词、行数精确等于 1000/800/300、
index.json 计数一致），任一断言失败即以非零状态退出。同一份 CSV 重复运行（含输出到
不同目录）产生的四个文件逐字节一致（已用 `cmp` 验证）。

## 4. 筛选与清洗规则（与脚本实现一一对应）

**排序（三个词库相同）**：按 ECDICT 词频序升序，`frq` 非零者优先、按 `frq` 从小到大；
`frq` 缺失/为 0 的词条排在后面，再按 `bnc` 非零优先、升序。即排序键为
`(frq>0 优先, frq 或极大值, bnc>0 优先, bnc 或极大值)`；仅在排序键完全相同时用
小写词形做确定性兜底。取通过全部过滤后的前 1000 / 800 / 300 条，并按小写词形去重。

**逐行排除规则**：

1. `word` 为空，或含任何空白字符（排除多词短语与多词专名，如 `'s Gravenhage`、
   `chicken stew`）。
2. `word` 不匹配 `^[A-Za-z][A-Za-z'’\-]*$`：排除含数字、点号、前导撇号或其他标点的
   headword（字母数字代码、带点缩写如 `U.S.A.`、`Mr.` 等）。
3. `phonetic` 清洗后为空（每个卡片必须有音标）。
4. `translation` 为空。
5. 缩写词：释义中出现 `abbr.` 词性标签或首个规范词性为 `abbr`；命中小型标题缩写表
   （`Mr/Mrs/Ms/Dr/Prof/St/Mt/Jr/Sr/etc/vs/Inc/Ltd/Co/Corp/Dept/Univ` 等，
   大小写不敏感）；裸附着词素 `n't` 排除。全大写且长度 ≥2 的 headword
   （`CPU`、`DNA`、`USA`、`TV`、`BBC` 等）在没有任何普通词性释义行时按缩写排除；
   但 ECDICT 把它当作普通词、带有完整 `n./v./a.` 释义行的全大写词（如 `CORE`，
   即核心 core）保留，headword 原样输出。
6. 纯专有名词：释义行带 `[人名]`、`[地名]`、`[男子名]`、`[女子名]`、
   `[英格兰人姓氏]`、`[姓氏]`、`[组织]`、`[机构]`、`[品牌]`、`[公司]`、`[学校]`、
   `[希腊神话]`/`[罗神]`/`[希神]` 等专名方括号标签、且没有普通词性释义行的条目排除。
   同时是普通词汇的大写词（`German`、`Christmas`、`African`、`Indian`、`Jewish`、
   `Christian`、`Soviet`、`Conservative`、`Islam`、`Egyptian`、`American`、代词 `I`）
   因带有普通词性释义而保留——它们本身就是四六级/基础词汇表的一部分。

**释义清洗规则**：

1. 翻译字段中的行分隔主要是字面量反斜杠+n（`\n` 两字符，52,999 行），另有 1 行使用
   字面 `\r\n`、36 行在引号字段内含真实 CR/LF/TAB；统一按字面 `\r`/`\n`/`\t`
   转义序列与真实换行切分，并清除其余 C0 控制字符。
2. 整条 `[网络]` 开头的行丢弃（网络/俚语义项污染核心词库）。
3. 剥离每行开头的词性前缀（`n.`、`vt.`、`a.`、`adv.` 等）；第一个能映射到规范词性
   的前缀写入 `pos` 列。
4. 剥离行首的领域方括号标签（`[计]`、`[经]`、`[医]`、`[化]`、`[法]` 等）；这些
   领域义项作为低优先级兜底，排在普通词性/无标签释义之后，仅用于补足义项
   （例如只有 `[计]` 释义的 `internet`）。
5. 义项按 `,` `，` `;` `；` 切分，切分时跟踪括号深度，括号内的逗号不切
   （如 `使(马,鹰等)戴头罩` 保持为一个义项）；去除控制字符、所有空白与括号字符
   （`（布质）面罩` → `布质面罩`），去重并保持顺序。
6. 单个义项超过 16 个字符的冗长注释（如 `data` 的
   `DOS内部命令:用于显示或设定系统的日期`）作为“very long entry”丢弃。
7. 最多取 3 个义项，用全角 `；` 连接；若连接后超过 40 字符则从末尾减少义项，
   单个义项仍超长时截断并加 `…`（实际三个词库最终 `meaning` 最大长度分别为
   18 / 19 / 21 字符，远低于上限）。

**校验结果**：三个文件均为合法 UTF-8、表头与约定完全一致、每行恰好 5 个 Tab 分隔
字段、无控制字符、无重复词；行数精确为 1000/800/300；`index.json` 为合法 JSON 且
计数与文件一致。独立校验脚本（仓库外 `/tmp` 下运行）与构建脚本内置校验均通过。

## 5. 处理脚本（与 `tools/build_decks.py` 逐字节一致）

下面嵌入的脚本就是仓库中的权威副本；可用
`sed -n '/^```python$/,/^```$/p' third_party/README.md` 提取后去掉围栏与
`tools/build_decks.py` 比对。

```python
#!/usr/bin/env python3
"""Build WordSpace bundled vocabulary decks from the ECDICT CSV database.

Source data (untrusted input):
    ECDICT by skywind3000, https://github.com/skywind3000/ECDICT , MIT License
    Expected file: ecdict.csv (UTF-8, 13 columns):
        word,phonetic,definition,translation,pos,collins,oxford,tag,bnc,frq,
        exchange,detail,audio

Usage:
    python3 -I build_decks.py /path/to/ecdict.csv [output_dir]

`output_dir` defaults to <repo>/app/src/main/assets/decks (the directory this
script's repository ships assets from). The script writes three TSV decks and
index.json there, then validates every output.

TSV contract (header is exactly):
    word<TAB>phonetic<TAB>pos<TAB>meaning<TAB>example

The `example` column is intentionally empty for every row: the ECDICT CSV does
not ship example sentences (its `detail`/`audio` fields are placeholders).
Examples are never invented.

Filtering and meaning-cleaning rules are documented in
third_party/README.md (which embeds this exact script).
"""

from __future__ import annotations

import csv
import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path

HEADER = ["word", "phonetic", "pos", "meaning", "example"]

# Frequency ranks are ordinal positions: smaller means more frequent.
# Missing ranks are 0/empty and sort after known ranks ("nonzero first").
RANK_INF = 10**9
MEANING_MAX_CHARS = 40
MAX_SENSES = 3
# Individual gloss fragments longer than this are verbose dictionary notes
# (e.g. a DOS command description) rather than short word senses; drop them.
MAX_SENSE_CHARS = 16

# ---------------------------------------------------------------------------
# Deck definitions
# ---------------------------------------------------------------------------

@dataclass(frozen=True)
class DeckSpec:
    file: str
    deck_id: str
    title_zh: str
    title_en: str
    limit: int
    require_tags: frozenset[str]
    exclude_tags: frozenset[str]


DECKS: list[DeckSpec] = [
    DeckSpec(
        file="cet4-core.tsv",
        deck_id="cet4-core",
        title_zh="CET-4 核心词",
        title_en="CET-4 Core",
        limit=1000,
        require_tags=frozenset({"cet4"}),
        exclude_tags=frozenset(),
    ),
    DeckSpec(
        file="cet6-core.tsv",
        deck_id="cet6-core",
        title_zh="CET-6 核心词",
        title_en="CET-6 Core",
        limit=800,
        require_tags=frozenset({"cet6"}),
        exclude_tags=frozenset({"cet4"}),
    ),
    DeckSpec(
        file="daily-300.tsv",
        deck_id="daily-300",
        title_zh="日常高频 300 词",
        title_en="Daily High-Frequency 300",
        limit=300,
        require_tags=frozenset(),
        exclude_tags=frozenset(),
    ),
]

SOURCE_LABEL = "ECDICT (MIT)"

# ---------------------------------------------------------------------------
# Text cleaning helpers
# ---------------------------------------------------------------------------

# Headwords we accept: ASCII letters, starting with a letter; internal
# apostrophes (don't, n't) and hyphens (well-known) are allowed. Anything with
# whitespace, digits, dots or other punctuation is rejected (multi-word names,
# dotted abbreviations, alphanumeric codes ...).
WORD_RE = re.compile(r"^[A-Za-z][A-Za-z'’\-]*$")

# ECDICT marks parts of speech as a leading "label." on each translation line.
# `a.` is ECDICT's adjective marker; `ad.`/`adv.` are adverbs.
POS_MAP = {
    "n": "n",
    "a": "adj",
    "adj": "adj",
    "ad": "adv",
    "adv": "adv",
    "v": "v",
    "vt": "vt",
    "vi": "vi",
    "aux": "aux",
    "modal": "aux",
    "prep": "prep",
    "conj": "conj",
    "pron": "pron",
    "num": "num",
    "art": "art",
    "int": "int",
    "interj": "int",
    "exclam": "int",
    "abbr": "abbr",
    "det": "det",
    "pl": "n",
    "vbl": "v",
}

LABEL_RE = re.compile(r"^([A-Za-z]+)\.\s*")
BRACKET_RE = re.compile(r"^\[([^\]]+)\]\s*")
# ECDICT separates translation lines with a literal backslash-n; one row uses
# a literal backslash-r-backslash-n, and a few rows contain real CR/LF/TAB
# control characters inside the quoted CSV field. Split on all of them.
LINE_SPLIT_RE = re.compile(r"\\[rnt]|[\r\n]+")
SENSE_SEPARATORS = frozenset(",，;；")
CONTROL_RE = re.compile(r"[\x00-\x1f\x7f]")

# Bracket tags that denote pure proper-name entries (people / places /
# organisations / mythological names). A row carrying one of these is dropped
# only when it has no ordinary POS sense line, so words that are both names
# and common vocabulary (e.g. "German") are kept.
NAME_BRACKET_TAGS = frozenset(
    {
        "人名", "地名", "男子名", "女子名", "英格兰人姓氏", "姓氏",
        "组织", "机构", "品牌", "公司", "学校",
        "希腊神话", "罗神", "希神", "希、罗神", "神话",
    }
)

# Mixed-case title / honorific abbreviations that the all-caps rule cannot
# catch (Mr, Mrs, Dr ...). Matched case-insensitively against the headword.
TITLE_ABBREVIATIONS = frozenset(
    {
        "mr", "mrs", "ms", "dr", "prof", "rev", "hon", "capt", "lt",
        "sgt", "gen", "col", "cmdr", "st", "mt", "jr", "sr",
        "etc", "vs", "approx", "inc", "ltd", "co", "corp", "dept",
        "univ", "govt",
    }
)

# Bare clitic suffixes are not standalone vocabulary cards.
BARE_CLITICS = frozenset({"n't"})


def strip_controls(text: str) -> str:
    """Remove C0/DEL control characters (tabs, stray CR/LF ...)."""
    return CONTROL_RE.sub("", text or "")


def clean_phonetic(value: str) -> str:
    """Trim a phonetic field and repair the handful of stray quote/comma quirks.

    Most phonetics are plain IPA-ish strings such as ``pɑ:t`` or
    ``ә'geinst``. Six high-frequency rows in the shipped CSV wrap the whole
    field in stray quotes with a leading comma (e.g. ``",pælis'tiniәn"``);
    strip that artefact.
    """
    phonetic = strip_controls(value).strip()
    phonetic = phonetic.strip('"').strip()
    phonetic = phonetic.lstrip(",;").strip()
    phonetic = phonetic.strip('"').strip()
    return phonetic


def split_senses(body: str) -> list[str]:
    """Split a gloss body on commas/semicolons, respecting parenthesis depth.

    E.g. ``使(马,鹰等)戴头罩`` must stay one sense because the comma is inside
    parentheses.
    """
    parts: list[str] = []
    current: list[str] = []
    depth = 0
    openers = "([（【"
    closers = ")]）】"
    for ch in body:
        if ch in openers:
            depth += 1
            current.append(ch)
        elif ch in closers:
            depth = max(0, depth - 1)
            current.append(ch)
        elif ch in SENSE_SEPARATORS and depth == 0:
            parts.append("".join(current))
            current = []
        else:
            current.append(ch)
    parts.append("".join(current))
    return parts


def clean_sense(fragment: str) -> str:
    """Normalise one meaning item: drop controls/whitespace and bracket chars."""
    sense = strip_controls(fragment)
    # Chinese glosses do not need spaces; removing parenthesis characters keeps
    # the embedded note text (e.g. （布质）面罩 -> 布质面罩).
    sense = re.sub(r"[()（）\[\]【】]", "", sense)
    sense = re.sub(r"\s+", "", sense)
    return sense.strip(" :：、")


def build_meaning(senses: list[str]) -> str:
    """Take up to MAX_SENSES senses, join with full-width semicolons, cap length."""
    if not senses:
        return ""
    chosen: list[str] = []
    for sense in senses[:MAX_SENSES]:
        candidate = "；".join(chosen + [sense])
        if len(candidate) <= MEANING_MAX_CHARS:
            chosen.append(sense)
        else:
            break
    if not chosen:
        # The first sense alone is too long: hard-cap it with an ellipsis.
        first = senses[0]
        chosen = [first[: MEANING_MAX_CHARS - 1] + "…"]
    return "；".join(chosen)


def parse_translation(translation: str) -> tuple[str, list[str], bool, bool]:
    """Parse an ECDICT translation field.

    Returns ``(pos, senses, has_abbr_label, has_general_pos_line)`` where
    ``senses`` are cleaned, deduplicated and ordered general-gloss first,
    domain-tagged lines (``[计]``, ``[经]`` ...) as lower-priority fallback.
    ``[网络]`` (internet-slang) lines are dropped entirely.
    """
    pos = ""
    senses: list[str] = []
    domain_bodies: list[str] = []
    seen: set[str] = set()
    has_abbr_label = False
    has_general_pos_line = False

    def add_senses(body: str, target: list[str]) -> None:
        for fragment in split_senses(body):
            sense = clean_sense(fragment)
            if not sense or sense in seen:
                continue
            if len(sense) > MAX_SENSE_CHARS:
                # Verbose note / "very long entry": skip rather than ship it.
                continue
            seen.add(sense)
            target.append(sense)

    for raw_line in LINE_SPLIT_RE.split(translation or ""):
        line = raw_line.strip()
        if not line:
            continue

        bracket_match = BRACKET_RE.match(line)
        bracket_tag = bracket_match.group(1) if bracket_match else None
        if bracket_tag == "网络":
            # Explicitly excluded: network / slang senses pollute core decks.
            continue

        label_match = LABEL_RE.match(line)
        label = label_match.group(1).lower() if label_match else None
        if label == "abbr":
            has_abbr_label = True
        if label and not pos:
            canonical = POS_MAP.get(label)
            if canonical:
                pos = canonical

        body = line
        if label_match:
            body = LABEL_RE.sub("", body, count=1)
        body = body.strip()

        body_bracket = BRACKET_RE.match(body)
        is_domain_line = body_bracket is not None
        if body_bracket:
            body = BRACKET_RE.sub("", body, count=1).strip()

        if not body:
            continue

        if not is_domain_line and label in POS_MAP:
            has_general_pos_line = True

        if is_domain_line:
            # Domain-tagged glosses ([计], [经], [医] ...) are lower-priority
            # fallback senses; they only fill slots after general glosses.
            domain_bodies.append(body)
        else:
            add_senses(body, senses)

    for body in domain_bodies:
        add_senses(body, senses)

    return pos, senses, has_abbr_label, has_general_pos_line


def has_pure_name_tag(translation: str) -> bool:
    for raw_line in LINE_SPLIT_RE.split(translation or ""):
        match = BRACKET_RE.match(raw_line.strip())
        if match and match.group(1) in NAME_BRACKET_TAGS:
            return True
    return False


def parse_rank(value: str | None) -> int:
    try:
        return int((value or "").strip())
    except (TypeError, ValueError):
        return 0


def frequency_key(row: dict[str, str]) -> tuple[int, int, int, int]:
    """Sort key: frq ascending (known first), then bnc ascending (known first)."""
    frq = parse_rank(row.get("frq"))
    bnc = parse_rank(row.get("bnc"))
    return (
        0 if frq > 0 else 1,
        frq if frq > 0 else RANK_INF,
        0 if bnc > 0 else 1,
        bnc if bnc > 0 else RANK_INF,
    )


@dataclass(frozen=True)
class Card:
    word: str
    phonetic: str
    pos: str
    meaning: str
    example: str = ""


def build_record(row: dict[str, str]) -> Card | None:
    """Apply every inclusion/cleaning rule to one ECDICT row.

    Returns a Card ready for TSV output, or None when the row must be excluded.
    """
    word = strip_controls(row.get("word") or "").strip()
    if not word or re.search(r"\s", word):
        # No empty headwords and no multi-word phrases / names.
        return None
    if not WORD_RE.match(word):
        # Digits, dots, leading apostrophes and other non-letter headwords
        # (alphanumeric codes, dotted abbreviations ...).
        return None

    phonetic = clean_phonetic(row.get("phonetic") or "")
    if not phonetic:
        # The deck contract requires a pronunciation for every card.
        return None

    translation = row.get("translation") or ""
    if not translation.strip():
        return None

    pos, senses, has_abbr_label, has_general_pos = parse_translation(translation)
    meaning = build_meaning(senses)
    if not meaning:
        return None

    word_lower = word.lower()

    # Abbreviations: explicit abbr. label, or a title abbreviation such as Mr.
    if has_abbr_label or pos == "abbr":
        return None
    if word_lower in TITLE_ABBREVIATIONS:
        return None
    if word_lower in BARE_CLITICS:
        return None

    # All-caps headwords (CPU, DNA, USA ...) are abbreviations unless ECDICT
    # treats the entry as an ordinary lexeme with full POS senses (CORE, OK).
    if re.fullmatch(r"[A-Z][A-Z0-9]{1,}", word) and not has_general_pos:
        return None

    # Pure proper-noun entries (person/place/org tags without a normal POS
    # gloss line) are excluded. Capitalised common vocabulary that ECDICT
    # supplies with ordinary senses (German, Christmas, African ...) stays.
    if has_pure_name_tag(translation) and not has_general_pos:
        return None

    return Card(word=word, phonetic=phonetic, pos=pos, meaning=meaning, example="")


# ---------------------------------------------------------------------------
# Deck construction / output / validation
# ---------------------------------------------------------------------------

def load_rows(csv_path: Path) -> list[dict[str, str]]:
    with csv_path.open("r", encoding="utf-8", newline="") as handle:
        reader = csv.DictReader(handle)
        if reader.fieldnames is None or "word" not in reader.fieldnames:
            raise SystemExit(
                f"ERROR: {csv_path} does not look like ECDICT ecdict.csv "
                f"(header={reader.fieldnames!r})"
            )
        return list(reader)


def select_deck(rows: list[dict[str, str]], spec: DeckSpec) -> list[Card]:
    candidates: list[tuple[tuple[int, int, int, int], str, Card]] = []
    for row in rows:
        tags = frozenset((row.get("tag") or "").split())
        if spec.require_tags and not spec.require_tags <= tags:
            continue
        if spec.exclude_tags and tags & spec.exclude_tags:
            continue
        card = build_record(row)
        if card is None:
            continue
        candidates.append((frequency_key(row), card.word.lower(), card))

    # Frequency order; word is only a deterministic tie-breaker for identical
    # ranks (which only happen among the zero-rank tail).
    candidates.sort(key=lambda item: (item[0], item[1]))

    selected: list[Card] = []
    seen_lower: set[str] = set()
    for _key, word_lower, card in candidates:
        if word_lower in seen_lower:
            continue
        seen_lower.add(word_lower)
        selected.append(card)
        if len(selected) >= spec.limit:
            break
    return selected


def write_tsv(path: Path, cards: list[Card]) -> None:
    with path.open("w", encoding="utf-8", newline="\n") as handle:
        handle.write("\t".join(HEADER) + "\n")
        for card in cards:
            handle.write(
                "\t".join(
                    [card.word, card.phonetic, card.pos, card.meaning, card.example]
                )
                + "\n"
            )


def validate_tsv(path: Path, expected_count: int) -> list[list[str]]:
    raw = path.read_bytes()
    text = raw.decode("utf-8")  # raises UnicodeDecodeError if not UTF-8
    lines = text.split("\n")
    if lines[-1] != "":
        raise AssertionError(f"{path.name}: file does not end with a newline")
    data_lines = lines[:-1]
    if data_lines[0] != "\t".join(HEADER):
        raise AssertionError(f"{path.name}: bad header: {data_lines[0]!r}")

    rows: list[list[str]] = []
    words: list[str] = []
    for line_number, line in enumerate(data_lines[1:], start=2):
        columns = line.split("\t")
        if len(columns) != len(HEADER):
            raise AssertionError(
                f"{path.name}:{line_number}: expected 5 columns, got {len(columns)}: {line!r}"
            )
        if any(any(ch in field for ch in "\r\n\t") for field in columns):
            raise AssertionError(f"{path.name}:{line_number}: control char in field")
        rows.append(columns)
        words.append(columns[0])

    if len(words) != len(set(words)):
        duplicates = sorted({w for w in words if words.count(w) > 1})
        raise AssertionError(f"{path.name}: duplicate words: {duplicates[:10]}")
    lower_words = [w.lower() for w in words]
    if len(lower_words) != len(set(lower_words)):
        raise AssertionError(f"{path.name}: case-insensitive duplicate words")
    if len(rows) != expected_count:
        raise AssertionError(
            f"{path.name}: expected {expected_count} rows, found {len(rows)}"
        )
    return rows


def main(argv: list[str]) -> int:
    if len(argv) < 2:
        print(__doc__)
        return 2
    csv_path = Path(argv[1]).expanduser().resolve()
    if not csv_path.is_file():
        print(f"ERROR: CSV not found: {csv_path}", file=sys.stderr)
        return 2

    if len(argv) >= 3:
        out_dir = Path(argv[2]).expanduser().resolve()
    else:
        out_dir = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "decks"
    out_dir.mkdir(parents=True, exist_ok=True)

    print(f"ECDICT deck builder")
    print(f"  csv     : {csv_path} ({csv_path.stat().st_size} bytes)")
    print(f"  out dir : {out_dir}")

    rows = load_rows(csv_path)
    print(f"  rows loaded: {len(rows)}")

    index_entries: list[dict[str, object]] = []
    report: list[tuple[DeckSpec, list[Card], list[list[str]], Path]] = []

    for spec in DECKS:
        cards = select_deck(rows, spec)
        tsv_path = out_dir / spec.file
        write_tsv(tsv_path, cards)
        validated = validate_tsv(tsv_path, spec.limit)
        index_entries.append(
            {
                "id": spec.deck_id,
                "title_zh": spec.title_zh,
                "title_en": spec.title_en,
                "file": spec.file,
                "count": len(cards),
                "source": SOURCE_LABEL,
            }
        )
        report.append((spec, cards, validated, tsv_path))
        print(
            f"  {spec.file}: {len(cards)} rows, {tsv_path.stat().st_size} bytes "
            f"[validated: header / 5 columns / unique / UTF-8]"
        )

    index_path = out_dir / "index.json"
    index_path.write_text(
        json.dumps(index_entries, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    # index.json must itself be valid UTF-8 JSON with matching counts.
    reloaded = json.loads(index_path.read_text(encoding="utf-8"))
    assert len(reloaded) == len(DECKS)
    for entry, spec in zip(reloaded, DECKS):
        assert entry["file"] == spec.file
        assert entry["count"] == spec.limit

    print(f"  index.json: {index_path} ({index_path.stat().st_size} bytes)")
    print("VALIDATION OK")

    for spec, cards, _validated, tsv_path in report:
        print(f"\n=== {spec.file} first 5 rows ===")
        print("\t".join(HEADER))
        for card in cards[:5]:
            print("\t".join([card.word, card.phonetic, card.pos, card.meaning, card.example]))

    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
```

## 6. 再分发注意

- 本目录 `ECDICT/LICENSE` 是 ECDICT 上游 MIT 许可证全文，随词库数据一并保留；
  若 WordSpace 后续在应用内“关于/开源许可”页面列出第三方数据，应同时展示该
  MIT 许可文本与 ECDICT 仓库链接。
- 重新生成词库时，请固定上游提交与 `ecdict.csv` 的 SHA-256（见第 1 节），并在
  数据更新后重新运行脚本、重新执行第 3 节的校验与抽样人工检查。
- 下载的 `ecdict.csv` 是不可信数据：不要在该目录内运行解释器或构建工具，处理脚本
  放在仓库 `tools/` 下并以 `python3 -I` 运行；脚本只使用 Python 标准库，不执行
  CSV 中的任何内容。
