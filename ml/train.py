import collections
import concurrent.futures
import hashlib
import json
from lectures import lectures
import math
import pathlib
import re
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[1]
URL = "https://datasets-server.huggingface.co/rows?dataset=kuznetsoffandrey%2Fsberquad&config=sberquad&split=train&length=100&offset="
TOKEN = re.compile(r"[^\W_]+", re.UNICODE)


def fetch(offset):
    with urllib.request.urlopen(URL + str(offset), timeout=90) as response:
        return [r["row"] for r in json.load(response)["rows"]]


def features(word):
    lower = word.lower()
    return ["w:" + lower, "s:" + lower[-2:], "l:" + str(min(len(word), 12)),
            "d:" + str(int(word.isdigit())), "u:" + str(int(word[0].isupper()))]


def examples(rows):
    for row in rows:
        text = row["context"]
        answer = row["answers"]["text"][0]
        start = row["answers"]["answer_start"][0]
        if text[start:start + len(answer)] != answer:
            continue
        left = max(text.rfind(c, 0, start) for c in ".!?\n") + 1
        right = re.search(r"[.!?\n]", text[start + len(answer):])
        end = start + len(answer) + right.start() if right else len(text)
        tokens = [(m.group(), start <= left + m.start() < start + len(answer))
                  for m in TOKEN.finditer(text[left:end])]
        if any(y for _, y in tokens) and any(not y for _, y in tokens):
            yield text, tokens


def main():
    with concurrent.futures.ThreadPoolExecutor(5) as pool:
        rows = [r for batch in pool.map(fetch, range(0, 2000, 100)) for r in batch]
    counts = collections.defaultdict(lambda: [0, 0])
    totals = [0, 0]
    test = []
    train = 0
    lecture_rows = list(lectures(ROOT / "ml/lectures.json"))
    documents = sorted({path for path, _ in lecture_rows}, key=lambda p: hashlib.sha256(p.encode()).digest())
    held_out = set(documents[:max(1,len(documents)//5)])
    lecture_test = []
    for context, tokens in lecture_rows + list(examples(rows)):
        if (context in held_out if context.endswith(".tex") else int(hashlib.sha256(context.encode()).hexdigest(), 16) % 5 == 0):
            (lecture_test if context.endswith(".tex") else test).append(tokens)
            continue
        train += 1
        for word, label in tokens:
            totals[label] += 1
            for key in features(word):
                counts[key][label] += 1
    weights = {k: round(math.log((p+1)/(n+1)*totals[0]/totals[1]), 5)
               for k, (n,p) in counts.items() if n+p >= 3}
    hits = baseline = 0
    for tokens in test:
        hits += max(tokens, key=lambda x: sum(weights.get(k,0) for k in features(x[0])))[1]
        baseline += max(tokens, key=lambda x: len(x[0]))[1]
    for dest in ["android/app/src/nativeAssets/weights.json", "ios/Trail/weights.json"]:
        path = ROOT / dest
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(weights,ensure_ascii=False),encoding="utf8")
    print("lecture rows", len(lecture_rows), "test", len(lecture_test), "hits", sum(max(t,key=lambda x: sum(weights.get(k,0) for k in features(x[0])))[1] for t in lecture_test), "baseline",sum(max(t,key=lambda x:len(x[0]))[1] for t in lecture_test))
    print(f"train={train} test={len(test)} hit={hits} longest={baseline} features={len(weights)}")


if __name__ == "__main__":
    main()


