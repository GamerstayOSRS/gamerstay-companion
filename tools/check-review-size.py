"""Estimate Gamerstay's review size, not RuneLite's official count or approval."""
import os
from pathlib import Path
import re

import tiktoken

# Leave space for differences between our estimate and the Hub's private counter.
PROJECT_BUDGET = 195_000
HUB_THRESHOLD = 200_000
SOURCE = Path(__file__).resolve().parents[1] / "src/main/java"

# Java 11 literals can contain comment markers (e.g. https:// and quoted regexes).
JAVA_PARTS = re.compile(
    r'"(?:\\.|[^"\\])*"'     # string
    r"|'(?:\\.|[^'\\])*'"    # character
    r"|//[^\r\n]*|/\*.*?\*/", # line or block comment
    re.DOTALL,
)


def without_comments(source):
    return JAVA_PARTS.sub(lambda match: "" if match[0].startswith("/") else match[0], source)


def main():
    files = sorted(SOURCE.rglob("*.java"))
    if not files:
        raise SystemExit("No main Java files found. Check the checkout and source layout.")
    encoding = tiktoken.get_encoding("o200k_base")
    total = sum(len(encoding.encode_ordinary(without_comments(path.read_text(encoding="utf-8"))))
                for path in files)
    report = (
        f"Estimated review size: **{total:,} tokens** ({len(files)} production Java files).\n\n"
        f"Project budget: {PROJECT_BUDGET:,}. RuneLite automatic review threshold: {HUB_THRESHOLD:,}.\n\n"
        "Local estimate using o200k_base without Java comments. Excludes tests, resources and docs. "
        "Only RuneLite can confirm eligibility and approval."
    )
    print(report)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
            print(report, file=summary)
    if total > PROJECT_BUDGET:
        raise SystemExit(f"Estimated review size exceeds our budget by {total - PROJECT_BUDGET:,} tokens.")


if __name__ == "__main__":
    main()
