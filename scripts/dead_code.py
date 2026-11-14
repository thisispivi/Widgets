#!/usr/bin/env python3
"""Fails when the code has declarations or dependencies nothing uses.

The Kotlin counterpart of knip for this repository. Detekt already catches unused
private members, ktfmt removes unused imports, and the app's Lint run
(checkDependencies) catches unused resources in every module. What none of them
see is:

- an internal or public declaration that nothing else references, because the
  compiler only warns about unused private ones;
- a version-catalog library or plugin that no build file uses.

A declaration counts as used when its name appears anywhere else in the Kotlin,
Gradle or XML sources, tests included. That is a name match, not a resolved
reference, so it errs towards "used": it never flags live code, and it can miss
dead code whose name is shared with something live. Overrides, Hilt modules and
previews are skipped: generated code or the IDE calls them.

Run from the repository root: python3 scripts/dead_code.py
"""

import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SKIPPED_DIRS = {"build", ".gradle", ".git", ".idea", "third_party"}
DECLARATION = re.compile(
    r"^\s*(?:(?:public|internal|private|protected|inline|suspend|data|sealed|enum|abstract"
    r"|open|const|operator|infix|tailrec|value|annotation|companion)\s+)*"
    r"(?:fun|val|var|class|object|interface|typealias)\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)"
)
# Called by generated code, the framework or the IDE, never by name in the sources.
GENERATED_CALLERS = ("@Provides", "@Binds", "@Preview", "@Module", "@EntryPoint")


def sources(*suffixes):
    for path in ROOT.rglob("*"):
        if path.suffix in suffixes and not SKIPPED_DIRS.intersection(path.parts):
            yield path


def unused_declarations(texts, words):
    found = []
    for path, text in texts.items():
        if path.suffix != ".kt" or "test" in path.parts:
            continue
        lines = text.splitlines()
        if any(caller in text for caller in ("@Module", "@EntryPoint")):
            continue
        for index, line in enumerate(lines):
            if "override " in line or line.lstrip().startswith(("//", "*", "/*")):
                continue
            match = DECLARATION.match(line)
            if not match:
                continue
            above = " ".join(lines[max(0, index - 3) : index])
            if any(caller in above or caller in line for caller in GENERATED_CALLERS):
                continue
            name = match.group(1)
            if words[name] <= 1:
                found.append(f"{path.relative_to(ROOT)}:{index + 1}: {name} is never used")
    return found


def unused_catalog_entries(texts):
    catalog = (ROOT / "gradle" / "libs.versions.toml").read_text(encoding="utf-8")
    builds = "\n".join(t for p, t in texts.items() if p.suffix in (".kts", ".kt"))
    found = []
    section = None
    for line in catalog.splitlines():
        header = re.match(r"^\[(\w+)\]", line)
        if header:
            section = header.group(1)
            continue
        entry = re.match(r"^([a-z0-9-]+)\s*=", line)
        if not entry or section not in ("libraries", "plugins"):
            continue
        alias = entry.group(1)
        accessor = alias.replace("-", ".")
        prefix = "libs." if section == "libraries" else "libs.plugins."
        if section == "libraries" and alias == "ktfmt":
            continue  # Listed only so Dependabot bumps the formatter Spotless downloads.
        used = re.search(rf"{re.escape(prefix + accessor)}\b", builds) or f'"{alias}"' in builds
        if not used:
            found.append(f"gradle/libs.versions.toml: {section} entry {alias} is never used")
    versions = re.findall(r"^([A-Za-z0-9]+)\s*=", catalog.split("[libraries]")[0], re.M)
    for version in versions:
        if f'"{version}"' not in catalog.split("[libraries]", 1)[1]:
            found.append(f"gradle/libs.versions.toml: version {version} is never used")
    return found


def main():
    texts = {p: p.read_text(encoding="utf-8", errors="ignore") for p in sources(".kt", ".kts", ".xml")}
    words = Counter()
    for text in texts.values():
        words.update(re.findall(r"\b\w+\b", text))
    findings = unused_declarations(texts, words) + unused_catalog_entries(texts)
    for finding in findings:
        print(finding)
    if findings:
        print(f"\n{len(findings)} unused; delete them or use them.", file=sys.stderr)
        return 1
    print("No unused declarations or catalog entries.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
