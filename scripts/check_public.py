#!/usr/bin/env python3
"""Scan tracked files, nested artifacts and reachable Git history for private terms."""
import io
import os
from pathlib import Path
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def scan(data, label, terms):
    raw = data.lower()
    if any(term in raw for term in terms):
        raise SystemExit(f"Private text found in {label}")
    if data.startswith(b"PK") and zipfile.is_zipfile(io.BytesIO(data)):
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            for entry in archive.infolist():
                scan(archive.read(entry), f"{label}/{entry.filename}", terms)


def main():
    words = os.environ.get("PRIVATE_TERMS", "").lower().splitlines()
    terms = [word.encode(enc) for word in words if word for enc in ("utf-8", "utf-16le", "utf-16be")]
    if not terms:
        raise SystemExit("Set PRIVATE_TERMS to newline-separated private terms for this check")
    tracked = git("ls-files", "-z")
    scan(tracked, "tracked paths", terms)
    for name in tracked.split(b"\0"):
        if name:
            path = Path(os.fsdecode(name))
            scan((ROOT / path).read_bytes(), str(path), terms)
    refs = git("for-each-ref", "--format=%(objectname) %(refname)")
    scan(refs, "refs", terms)
    ids = {line.split()[0] for line in git("rev-list", "--all", "--objects").splitlines()}
    ids.update(line.split()[0] for line in refs.splitlines())
    ids.update(line.split()[1] for line in git("ls-files", "-s").splitlines())
    data = subprocess.check_output(
        ["git", "cat-file", "--batch"], cwd=ROOT, input=b"\n".join(ids) + b"\n"
    )
    scan(data, "Git metadata or file contents", terms)
    stream = io.BytesIO(data)
    while header := stream.readline():
        oid, kind, size = header.split()
        content = stream.read(int(size))
        if kind == b"blob" and content.startswith(b"PK"):
            scan(content, oid.decode(), terms)
        stream.read(1)
    print(f"Checked {tracked.count(bytes([0]))} tracked paths and {len(ids)} Git objects")


if __name__ == "__main__":
    main()
