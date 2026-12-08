"""Summarize manual meaning judgements and the automated format check."""
import argparse
import csv
from pathlib import Path

HERE = Path(__file__).resolve().parent
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--write", action="store_true")
args = parser.parse_args()

# Each set contains the one-based rows judged to have a material meaning error.
# Formatting issues alone do not count here. Equivalent context-specific answers can pass.
FAILURES = {
    "base": {4, 7, 13, 21, 22, 24, 26, 30, 31, 47, 49, 52, 60, 61, 62, 69, 71, 75, 77, 78, 82, 84, 91, 92, 93, 94, 97, 100},
    "pilot": {1, 7, 10, 14, 22, 24, 26, 28, 30, 31, 43, 49, 50, 56, 58, 59, 62, 64, 68, 73, 75, 77, 78, 79, 80, 82, 83, 84, 87, 90, 91, 92, 94, 95, 96, 97},
    "pilot2": {2, 5, 7, 11, 14, 22, 26, 27, 31, 32, 36, 38, 46, 50, 51, 52, 56, 59, 64, 66, 69, 71, 72, 75, 78, 79, 80, 82, 83, 90, 91, 93, 94, 96, 98},
}


def read(name):
    with (HERE / "runs" / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


first = read("fresh-eval.csv")
assert len(first) == 100
runs = {"base": ("base", first), "pilot": ("tuned", first)}
if "pilot2" in FAILURES:
    second = read("fresh-eval-pilot2.csv")
    assert len(second) == 100
    for a, b in zip(first, second, strict=True):
        assert all(a[key] == b[key] for key in ("word", "sentence", "part", "definition", "base"))
    runs["pilot2"] = ("tuned", second)

for label, (column, rows) in runs.items():
    passing = sum(index not in FAILURES[label] for index in range(1, len(rows) + 1))
    fmt = sum(row[f"{column}_format"] == "True" for row in rows)
    both = sum(index not in FAILURES[label] and row[f"{column}_format"] == "True"
               for index, row in enumerate(rows, 1))
    print(f"{label}: meaning {passing}, format {fmt}, both {both} / {len(rows)}")

if args.write:
    with (HERE / "runs/fresh-eval-graded.csv").open("w", encoding="utf-8", newline="") as stream:
        fields = ["word", "sentence", "part", "definition"]
        writer = csv.DictWriter(stream, fieldnames=fields + [
            f"{label}_{field}" for label in runs for field in ("answer", "meaning", "format")
        ])
        writer.writeheader()
        for index, row in enumerate(first, 1):
            result = {field: row[field] for field in fields}
            for label, (column, rows) in runs.items():
                result[f"{label}_answer"] = rows[index - 1][column]
                result[f"{label}_meaning"] = index not in FAILURES[label]
                result[f"{label}_format"] = rows[index - 1][f"{column}_format"]
            writer.writerow(result)
