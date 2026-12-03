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
