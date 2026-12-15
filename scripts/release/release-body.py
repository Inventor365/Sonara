#!/usr/bin/env python3
"""
The GitHub release page for one version: that version's section of docs/RELEASE_NOTES.md,
a short "which file do I download" table, and a link to every older version's notes.

The release page used to carry the whole RELEASE_NOTES.md, years of screenshots included, and
people had to scroll past all of it to reach the downloads.

    release-body.py <version> [notes.md] > body.md
"""
import re
import sys

REPO = "Inventor365/Sonara"
HEADING = re.compile(r"^#{1,2} Sonara `v(\d+(?:\.\d+)+)`", re.M)


def section(notes: str, version: str) -> str:
    heads = list(HEADING.finditer(notes))
    for i, h in enumerate(heads):
        if h.group(1) == version:
            end = heads[i + 1].start() if i + 1 < len(heads) else len(notes)
            body = notes[h.start():end].strip()
            return re.sub(r"\n-{3,}\s*$", "", body).strip()
    raise SystemExit(f"docs/RELEASE_NOTES.md has no section for v{version}")


def tidy(body: str) -> str:
    """One picture per release page: the first image stays, screenshot tables and the rest go."""
    body = re.sub(r"<table>.*?</table>\s*", "", body, flags=re.S)
    seen = False

    def keep_first(m: "re.Match[str]") -> str:
        nonlocal seen
        if seen:
            return ""
        seen = True
        return m.group(0)

    body = re.sub(r"^!\[[^\]]*\]\([^)]*\)[ \t]*\n?", keep_first, body, flags=re.M)
    body = re.sub(r"^#{2,3} Screenshots\s*\n(?=#|\Z)", "", body, flags=re.M)
    return re.sub(r"\n{3,}", "\n\n", body).strip()


def downloads(v: str) -> str:
    return f"""## Which file do I need?

| Device | Download |
|---|---|
| Android phone or tablet | `Sonara-v{v}_arm64-v8a.apk` (nearly every phone since 2017), or `Sonara-v{v}.apk` if unsure |
| Android TV | `SonaraTV-v{v}.apk` |
| Wear OS | `SonaraWear-v{v}.apk` |
| Windows | `Sonara-{v}-windows-x64.msi` (updates itself), the `-setup.exe`, or the portable `.zip` |
| Mac with Apple silicon (M1 and later) | `Sonara-{v}-macos-arm64.dmg` |
| Mac with Intel | `Sonara-{v}-macos-x64.dmg` |
| Linux | `.AppImage`, `.deb` or `.rpm` |

On a Mac, open the DMG and drag Sonara onto Applications. The first time, macOS asks you to allow it: System Settings › Privacy & Security › **Open Anyway**.

`SHA256SUMS.txt` lists every file's checksum. Older versions' notes: [docs/RELEASE_NOTES.md](https://github.com/{REPO}/blob/main/docs/RELEASE_NOTES.md)."""


def main() -> None:
    version = sys.argv[1].lstrip("v")
    path = sys.argv[2] if len(sys.argv) > 2 else "docs/RELEASE_NOTES.md"
    with open(path, encoding="utf-8") as fh:
        notes = fh.read()
    print(tidy(section(notes, version)) + "\n\n---\n\n" + downloads(version))


if __name__ == "__main__":
    main()
