#!/usr/bin/env python3
"""Build the Maven repository and SHA-256 manifest. Isolate prereleases from app installs."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
VERSION = "2.3.0-rc.1"
RELEASE_DIR = ROOT / ("build/preview" if "-" in VERSION else "artifacts/release")
MAVEN_DIR = RELEASE_DIR / "maven"
MODULES = [
    "hyperos-ui-motion",
    "hyperos-ui-core",
    "hyperos-ui-screens",
    "hyperos-ui-mod",
    "hyperos-ui-test",
]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    if MAVEN_DIR.exists():
        shutil.rmtree(MAVEN_DIR)
    MAVEN_DIR.mkdir(parents=True, exist_ok=True)

    fleet_build = Path.home() / ".local" / "bin" / "fleet-build"
    tasks = [
        ":hyperos-ui-lint:test",
        ":hyperos-ui-core:testDebugUnitTest",
        ":hyperos-ui-screens:testDebugUnitTest",
        ":hyperos-ui-motion:testDebugUnitTest",
        ":hyperos-ui-motion:publishReleasePublicationToLocalReleaseRepository",
        ":hyperos-ui-core:publishReleasePublicationToLocalReleaseRepository",
        ":hyperos-ui-screens:publishReleasePublicationToLocalReleaseRepository",
        ":hyperos-ui-mod:publishReleasePublicationToLocalReleaseRepository",
        ":hyperos-ui-test:publishReleasePublicationToLocalReleaseRepository",
    ]
    if fleet_build.exists():
        build = subprocess.Popen([
            str(fleet_build), "auto", "--quiet", "--project", str(ROOT),
            "--artifact", f"{MAVEN_DIR.relative_to(ROOT)}/**/*", "--", "./gradlew", *tasks,
        ], cwd=ROOT, stdout=subprocess.PIPE, text=True)
        output = None
        for line in build.stdout:
            print(line, end="", flush=True)
            if line.startswith("Results: "):
                output = Path(line.removeprefix("Results: ").strip())
        if build.wait():
            raise SystemExit("Gradle build failed")
        if not any(MAVEN_DIR.rglob("*.aar")):
            if output is None:
                raise SystemExit("Missing remote artifacts")
            shutil.copytree(output / "artifacts" / MAVEN_DIR.relative_to(ROOT), MAVEN_DIR, dirs_exist_ok=True)
    else:
        subprocess.run([str(ROOT / "gradlew"), *tasks], cwd=ROOT, check=True)

    for module in MODULES:
        base = MAVEN_DIR / "dev/hyperkit" / module / VERSION
        for suffix in (".aar", "-sources.jar", ".pom", ".module"):
            if not (base / f"{module}-{VERSION}{suffix}").is_file():
                raise SystemExit(f"Missing {module} {VERSION} {suffix}")

    files = {}
    for p in sorted(MAVEN_DIR.rglob("*")):
        if p.is_file():
            rel = p.relative_to(MAVEN_DIR).as_posix()
            files[rel] = {
                "size": p.stat().st_size,
                "sha256": sha256_file(p),
            }

    manifest = {
        "version": VERSION,
        "groupId": "dev.hyperkit",
        "artifacts": MODULES,
        "files": files,
    }
    manifest_path = RELEASE_DIR / "release.json"
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Packed HyperKit {VERSION} ({len(files)} files) into {RELEASE_DIR}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
