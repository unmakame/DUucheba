import concurrent.futures
import json
import re
import urllib.parse
import urllib.request

REVISION = "6b0b512c0edf002c55f42eafcb63e6e4f337784b"
BASE = "https://raw.githubusercontent.com/48a/hse-se-lecture-notes/" + REVISION + "/"


def lecture(path):
    with urllib.request.urlopen(BASE + urllib.parse.quote(path), timeout=60) as response:
        lines = response.read().decode("utf-8-sig").splitlines()
    terms = set()
    for line in lines:
        heading = re.search(r"\\(?:sub)*section\s*\{([^{}]+)", line)
        if heading:
            terms = {w[:4].lower() for w in re.findall("[А-Яа-яЁё]{4,}", heading[1])}
            continue
        words = re.findall("[А-Яа-яЁё]+", line)
        tokens = [(word, word.lower()[:4] in terms) for word in words]
        if len(tokens) >= 4 and any(y for _, y in tokens) and any(not y for _, y in tokens):
            yield path, tokens


def lectures(manifest):
    paths = json.loads(manifest.read_text(encoding="utf8"))
    with concurrent.futures.ThreadPoolExecutor(5) as pool:
        for batch in pool.map(lambda path: list(lecture(path)), paths):
            yield from batch
