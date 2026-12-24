import argparse
import csv
import gzip
import os
import re
import shutil
import sqlite3
import sys
import tempfile
import unicodedata

B0, B1 = "\ue000", "\ue001"
I0, I1 = "\ue002", "\ue003"
GAP = "\ue004"
HINT = "\ue005"


def make_key(text):
    t = unicodedata.normalize("NFD", text.lower())
    t = "".join(c for c in t if unicodedata.category(c) != "Mn")
    out = []
    for c in t:
        if c.isalnum() or c in "- ":
            out.append(c)
    t = "".join(out)
    t = re.sub(r" +", " ", t).strip()
    return t


CLASS_RE = re.compile(
    r"^(n|v|a|adv|p|num|pron|bentuk terikat|bentuk|klitik|"
    r"(?:prefiks|sufiks|infiks|konfiks|simulfiks)(?: [a-z]+)*)$")


EMPTY_PAREN = re.compile(r"\s*\((?:\s*|\s*(?:misalnya|mis\.|contoh|seperti)\s+)\)")
NUM_LINE = re.compile(r"^(\d+)\. (.*)$")
SECTION_RE = re.compile(r"^" + B0 + r"(.+?)" + B1 + r"\n(.*)$", re.S)
DEF_HEAD = B0 + "Definisi" + B1 + "\n"


def clean_text(text):
    """Membuang sisa kurung kosong dan tanda baca yatim akibat data sumber yang terpotong."""
    text = EMPTY_PAREN.sub("", text)
    text = re.sub(r"\s+([,;])", r"\1", text)
    text = re.sub(r"([,;])(?:\s*[,;])+", r"\1", text)
    text = re.sub(r"\s{2,}", " ", text).strip()
    text = re.sub(r"^[,;:]\s*", "", text)
    return re.sub(r"\s*[,;:]\s*$", "", text)


def dedupe(items, norm=lambda x: re.sub(r"[\W_]+", "", x.casefold())):
    seen, out = set(), []
    for it in items:
        k = norm(it)
        if k and k not in seen:
            seen.add(k)
            out.append(it)
    return out


def polish_definitions(lines):
    groups = []
    for line in lines:
        m = NUM_LINE.match(line)
        if m and groups and groups[-1][0] and int(m.group(1)) > 1:
            groups[-1][1].append(m.group(2))
        elif m and int(m.group(1)) == 1:
            groups.append([True, [m.group(2)]])
        else:
            groups.append([False, [m.group(2) if m else line]])
    seen, out = set(), []
    for _, items in groups:
        kept = []
        for it in items:
            it = clean_text(it)
            k = re.sub(r"[\W_]+", "", it.casefold())
            if k and k not in seen:
                seen.add(k)
                kept.append(it)
        if len(kept) == 1:
            out.append(kept[0])
        else:
            out.extend("%d. %s" % (i, t) for i, t in enumerate(kept, 1))
    return out


def polish_entry(body, more):
    """Merapikan satu entri (idempoten): definisi, contoh, dan turunan ganda atau kosong."""
    head, sep, rest = body.partition(DEF_HEAD)
    if not sep:
        return body, more
    cut = rest.find(HINT)
    rest = rest if cut < 0 else rest[:cut]
    defs = polish_definitions([l for l in rest.split("\n") if l.strip()])
    if not defs:
        return body, more
    head = re.sub(r"[ \t]+", " ", head)

    sections = []
    for chunk in (more or "").split("\n" + GAP):
        m = SECTION_RE.match(chunk)
        if not m:
            continue
        title, content = m.group(1), m.group(2)
        if title == "Turunan":
            items = dedupe([x.strip() for x in content.split(",") if x.strip()])
            content = ", ".join(items)
        else:
            items = dedupe([("\u2022 " + clean_text(l[2:]) if l.startswith("\u2022 ") else clean_text(l))
                            for l in content.split("\n") if l.strip()])
            items = [i for i in items if i.strip("\u2022 ")]
            content = "\n".join(items)
        if content:
            sections.append((title, content))

    new_body = head + DEF_HEAD + "\n".join(defs)
    if sections:
        new_body += HINT + I0 + "+ " + ", ".join(t for t, _ in sections) + I1
    new_more = ("\n" + GAP).join(B0 + t + B1 + "\n" + c for t, c in sections) or None
    return new_body, new_more


def split_list(value):
    return [x.strip() for x in value.split(" | ") if x.strip()]


def display_word(kata, lema):
    variants = []
    for v in split_list(lema):
        v = re.sub(r"\s*\(\d+\)$", "", v)
        v = re.sub(r"(?<=\w)\.(?=\w)", "", v)
        variants.append(v)
    for v in variants:
        if v == kata:
            return kata
    for v in variants:
        if make_key(v) == make_key(kata):
            return v
    return kata


def syllables(kata, lema):
    for v in split_list(lema):
        v = re.sub(r"\s*\(\d+\)$", "", v)
        if re.search(r"\w\.\w", v) and make_key(v.replace(".", "")) == make_key(kata):
            return re.sub(r"(?<=\w)\.(?=\w)", "·", v)
    return ""


def clean_meaning(text):
    text = re.sub(r"\s+", " ", text).strip()

    while True:
        new = re.sub(r"\s*[:;]\s*$", "", text).strip()
        new = re.sub(r"\s*[:;]\s*[:;]\s*$", "", new)
        if new == text:
            break
        text = new
    return text


def parse_group(group, kata):
    g = re.sub(r"\s+", " ", group).strip()
    note = ""

    m = re.match(r"^bentuk tidak baku:\s*(.*?)(?=\s*(?:\d+\.\s|\[)|$)", g)
    if m:
        note = m.group(1).strip().rstrip(";").strip()
        g = g[m.end():].strip()
        if len(note) >= 3:
            note = "Bentuk tidak baku: " + note
        else:
            note = ""

    m = re.match(r"^(?!\d+\.\s)(\S+) (?=(?:\d+\. )?\[)", g)
    if m and not m.group(1).startswith("["):
        g = g[m.end():]
    else:
        m2 = re.match(r"^(\S+) (?=\d+\. )", g)
        if m2:
            g = g[m2.end():]
        else:
            raw = group.strip()
            m3 = re.match(r"^(\S+)  +(?=\S)", raw)
            if m3 and not m3.group(1).startswith("[") and not re.match(r"^\d+\.$", m3.group(1)):
                g = re.sub(r"\s+", " ", raw[m3.end():]).strip()
            else:

                toks = set(re.split(r"[ \-]", kata.lower()))
                first = g.split(" ", 1)[0] if g else ""
                if " " in kata and first.lower() in toks and " " in g and not g.startswith("["):
                    g = g.split(" ", 1)[1]

    tag_re = re.compile(r"(?:(?<=\s)|^)(?:\d+\. )?\[([^\]]*)\]")
    spans = [m for m in tag_re.finditer(g) if CLASS_RE.match(m.group(1).strip())]
    meanings = []
    if spans:
        lead = re.sub(r"^\d+\.\s*", "", g[:spans[0].start()].strip())
        if lead:
            meanings.append(("", clean_meaning(lead)))
        for i, m in enumerate(spans):
            end = spans[i + 1].start() if i + 1 < len(spans) else len(g)
            meanings.append((m.group(1).strip(), clean_meaning(g[m.end():end])))
        return note, meanings

    marks = []
    pos = 0
    n = 1
    while True:
        m = re.compile(r"(?:^|(?<=\s))%d\. (?=\S)" % n).search(g, pos)
        if not m:
            break
        marks.append((m.start(), m.end()))
        pos = m.end()
        n += 1
    pieces = []
    if marks:
        lead = g[:marks[0][0]].strip()
        if lead:
            pieces.append(lead)
        for i, (s_, e_) in enumerate(marks):
            end = marks[i + 1][0] if i + 1 < len(marks) else len(g)
            pieces.append(g[e_:end])
    else:
        pieces.append(g)
    for p_ in pieces:
        meanings.append(("", clean_meaning(p_)))
    return note, meanings


def substitute_headword(example, kata):
    ex = re.sub(r"(?<![\w-])(--|~)(?![-])", lambda m: kata, example)
    return re.sub(r"\s+", " ", ex).strip()


def build_entry(r):
    kata = r["kata"].strip()
    word = display_word(kata, r["lema"])
    syl = syllables(kata, r["lema"])
    pel = r["pelafalan"].strip()

    notes = []
    groups = []
    for grp in r["makna"].split(" | "):
        if not grp.strip():
            continue
        note, meanings = parse_group(grp, kata)
        if note and note not in notes:
            notes.append(note)
        meanings = [(k, t) for (k, t) in meanings if t]
        if meanings:
            groups.append(meanings)

    uniq = []
    for g in groups:
        if g not in uniq:
            uniq.append(g)
    groups = uniq

    lines = []
    head = []
    if syl:
        head.append(syl)
    if pel:
        head.append("[" + pel + "]")
    if head:
        lines.append(I0 + " ".join(head) + I1)
    for note in notes:
        lines.append(I0 + note + I1)

    has_meaning = bool(groups)
    defs = []
    for gi, meanings in enumerate(groups):
        numbered = len(meanings) > 1
        for i, (k, t) in enumerate(meanings, 1):
            prefix = ("%d. " % i) if numbered else ""
            defs.append(prefix + t)

    if not has_meaning:
        defs.append("Arti belum tersedia pada data sumber.")

    sections = []
    contoh = [substitute_headword(x, word.lower() if word == kata else kata)
              for x in split_list(r["contoh"])]
    if contoh:
        sections.append(("Contoh", "\n".join("\u2022 " + c for c in contoh)))

    turunan = split_list(r["turunan"])
    if turunan:
        sections.append(("Turunan", ", ".join(turunan)))

    body = "\n".join(lines)
    if lines:
        body += "\n" + GAP
    body += B0 + "Definisi" + B1 + "\n" + "\n".join(defs)

    more = ("\n" + GAP).join(B0 + t + B1 + "\n" + c for t, c in sections)
    if sections:

        body += HINT + I0 + "+ " + ", ".join(t for t, _ in sections) + I1
    body, more = polish_entry(body, more if more else None)
    return word, kata, body, more, has_meaning


def write_db(entries, out_gz, keep_raw):
    out_gz = os.path.abspath(out_gz)
    os.makedirs(os.path.dirname(out_gz), exist_ok=True)
    # Basis data mentah disimpan di folder tools/, bukan di res/raw, agar tidak ikut dikemas ke APK.
    tmp_db = os.path.join(os.path.dirname(os.path.abspath(__file__)), "data.db")
    if os.path.exists(tmp_db):
        os.remove(tmp_db)

    db = sqlite3.connect(tmp_db)
    db.executescript("""
        PRAGMA journal_mode = OFF;
        PRAGMA synchronous = OFF;
        CREATE TABLE entries (
            id   INTEGER PRIMARY KEY,
            word TEXT,
            key  TEXT NOT NULL,
            len  INTEGER NOT NULL,
            body TEXT NOT NULL,
            more TEXT
        );
    """)
    db.executemany(
        "INSERT INTO entries (word, key, len, body, more) VALUES (?, ?, ?, ?, ?)",
        [(None if w == k else w, k, len(k), b, m) for (k, w, b, m) in entries])
    db.execute("CREATE INDEX idx_entries_key ON entries(key, len)")
    db.commit()
    db.execute("VACUUM")
    db.close()

    with open(tmp_db, "rb") as src, gzip.GzipFile(out_gz, "wb", compresslevel=9, mtime=0) as dst:
        shutil.copyfileobj(src, dst)
    raw_size = os.path.getsize(tmp_db)
    if not keep_raw:
        os.remove(tmp_db)
    print("Entri dimasukkan     : %d" % len(entries))
    print("Ukuran database      : %.1f MB" % (raw_size / 1048576))
    print("Ukuran kbbi_db.bin   : %.1f MB" % (os.path.getsize(out_gz) / 1048576))
    print("Ditulis ke           : %s" % out_gz)


def unique(entries):
    seen, out = set(), []
    for e in entries:
        if e not in seen:
            seen.add(e)
            out.append(e)
    return out


def from_csv(path):
    csv.field_size_limit(10 ** 9)
    with open(path, newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    entries, no_meaning = [], 0
    for r in rows:
        if not r["kata"].strip():
            continue
        word, kata, body, more, has_meaning = build_entry(r)
        key = make_key(kata)
        if not key:
            continue
        if not has_meaning:
            no_meaning += 1
            continue
        entries.append((key, word, body, more))
    print("Entri tanpa arti (dilewati): %d" % no_meaning)
    return entries


def from_gz(path):
    """Membaca kbbi_db.bin yang sudah ada dan merapikan tiap entri dengan polish_entry."""
    with tempfile.TemporaryDirectory() as tmp:
        raw = os.path.join(tmp, "data.db")
        with gzip.open(path, "rb") as src, open(raw, "wb") as dst:
            shutil.copyfileobj(src, dst)
        db = sqlite3.connect(raw)
        rows = db.execute("SELECT key, COALESCE(word, key), body, more FROM entries ORDER BY id").fetchall()
        db.close()
    return [(k, w) + polish_entry(b, m) for (k, w, b, m) in rows]


def main():
    ap = argparse.ArgumentParser(description="Membangun atau merapikan kbbi_db.bin ASN KBBI.")
    src = ap.add_mutually_exclusive_group(required=True)
    src.add_argument("--csv", help="bangun dari CSV berkolom kata, lema, pelafalan, makna, contoh, turunan")
    src.add_argument("--polish", metavar="DB_GZ", help="rapikan kbbi_db.bin yang sudah ada")
    ap.add_argument("--out", default=os.path.join(
        os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res",
        "raw", "kbbi_db.bin"))
    ap.add_argument("--keep-raw", action="store_true", help="simpan juga tools/data.db (tidak dikompres)")
    args = ap.parse_args()

    entries = from_csv(args.csv) if args.csv else from_gz(args.polish)
    entries.sort(key=lambda e: (e[0], e[1]))
    before = len(entries)
    entries = unique(entries)
    print("Entri ganda dibuang  : %d" % (before - len(entries)))
    write_db(entries, args.out, args.keep_raw)


if __name__ == "__main__":
    sys.exit(main())
