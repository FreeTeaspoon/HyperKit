#!/usr/bin/env python3
"""Build the Maven repository (HyperKit + patched Miuix) and SHA-256 manifest. Isolate prereleases from app installs."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
MIUIX_DIR = ROOT / "third_party" / "miuix"
VERSION = "2.3.1"
MIUIX_VERSION = "0.9.5-rc06.2"
RELEASE_DIR = ROOT / ("build/preview" if "-" in VERSION else "artifacts/release")
MAVEN_DIR = RELEASE_DIR / "maven"
MODULES = [
    "hyperos-ui-motion",
    "hyperos-ui-core",
    "hyperos-ui-screens",
    "hyperos-ui-mod",
    "hyperos-ui-test",
]
MIUIX_MODULES = [
    "miuix-core",
    "miuix-material",
    "miuix-squircle",
    "miuix-blur",
    "miuix-icons-symbol",
    "miuix-ui",
    "miuix-glass",
    "miuix-nav",
    "miuix-preference",
]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def run_gradle(project_dir: Path, tasks: list[str], artifact_glob: str | None = None) -> Path | None:
    fleet_build = Path.home() / ".local" / "bin" / "fleet-build"
    if fleet_build.exists():
        cmd = [str(fleet_build), "auto", "--quiet", "--project", str(project_dir)]
        if artifact_glob:
            cmd += ["--artifact", artifact_glob]
        cmd += ["--", "./gradlew", *tasks]
        build = subprocess.Popen(cmd, cwd=project_dir, stdout=subprocess.PIPE, text=True)
        output = None
        for line in build.stdout:
            print(line, end="", flush=True)
            if line.startswith("Results: "):
                output = Path(line.removeprefix("Results: ").strip())
        if build.wait():
            raise SystemExit(f"Gradle build failed in {project_dir}")
        return output
    subprocess.run([str(project_dir / "gradlew"), *tasks], cwd=project_dir, check=True)
    return None


def write_miuix_root_redirect(maven_dir: Path, module: str, ver: str) -> None:
    """Write minimal Gradle KMP root metadata redirecting Android consumers to <module>-android."""
    root_dir = maven_dir / "top/yukonga/miuix/kmp" / module / ver
    root_dir.mkdir(parents=True, exist_ok=True)
    android_module = f"{module}-android"
    available_at = {
        "url": f"../../{android_module}/{ver}/{android_module}-{ver}.module",
        "group": "top.yukonga.miuix.kmp",
        "module": android_module,
        "version": ver,
    }
    gradle_module = {
        "formatVersion": "1.1",
        "component": {
            "group": "top.yukonga.miuix.kmp",
            "module": module,
            "version": ver,
            "attributes": {"org.gradle.status": "release"},
        },
        "createdBy": {"gradle": {"version": "9.9.3"}},
        "variants": [
            {
                "name": "androidApiElements-published",
                "attributes": {
                    "org.gradle.category": "library",
                    "org.gradle.jvm.environment": "android",
                    "org.gradle.libraryelements": "aar",
                    "org.gradle.usage": "java-api",
                    "org.jetbrains.kotlin.platform.type": "androidJvm",
                },
                "available-at": available_at,
            },
            {
                "name": "androidRuntimeElements-published",
                "attributes": {
                    "org.gradle.category": "library",
                    "org.gradle.jvm.environment": "android",
                    "org.gradle.libraryelements": "aar",
                    "org.gradle.usage": "java-runtime",
                    "org.jetbrains.kotlin.platform.type": "androidJvm",
                },
                "available-at": available_at,
            },
            {
                "name": "androidSourcesElements-published",
                "attributes": {
                    "org.gradle.category": "documentation",
                    "org.gradle.dependency.bundling": "external",
                    "org.gradle.docstype": "sources",
                    "org.gradle.jvm.environment": "android",
                    "org.gradle.libraryelements": "jar",
                    "org.gradle.usage": "java-runtime",
                    "org.jetbrains.kotlin.platform.type": "androidJvm",
                },
                "available-at": available_at,
            },
        ],
    }
    (root_dir / f"{module}-{ver}.module").write_text(json.dumps(gradle_module, indent=2) + "\n", encoding="utf-8")
    pom = f"""<?xml version="1.0" encoding="UTF-8"?>
<project xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd" xmlns="http://maven.apache.org/POM/4.0.0"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
  <!-- do_not_remove: published-with-gradle-metadata -->
  <modelVersion>4.0.0</modelVersion>
  <groupId>top.yukonga.miuix.kmp</groupId>
  <artifactId>{module}</artifactId>
  <version>{ver}</version>
  <packaging>pom</packaging>
  <name>{module}</name>
  <url>https://github.com/compose-miuix-ui/miuix</url>
  <licenses>
    <license>
      <name>The Apache Software License, Version 2.0</name>
      <url>https://github.com/compose-miuix-ui/miuix/blob/main/LICENSE</url>
    </license>
  </licenses>
</project>
"""
    (root_dir / f"{module}-{ver}.pom").write_text(pom, encoding="utf-8")


def main() -> int:
    if MAVEN_DIR.exists():
        shutil.rmtree(MAVEN_DIR)
    MAVEN_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Build and publish consolidated patched Miuix Android artifacts (without Kotlin/Native targets)
    if not (MIUIX_DIR / "gradlew").is_file():
        raise SystemExit(f"Missing Miuix checkout at {MIUIX_DIR}")
    miuix_stage = MIUIX_DIR / "build" / "hyperkit-maven"
    if miuix_stage.exists():
        shutil.rmtree(miuix_stage)
    miuix_tasks = [
        f"-PmiuixVersion={MIUIX_VERSION}",
        "-PmiuixLocalRepo=build/hyperkit-maven",
        *[f":{m}:publishAndroidPublicationToLocalRepository" for m in MIUIX_MODULES],
    ]
    miuix_out = run_gradle(MIUIX_DIR, miuix_tasks, "build/hyperkit-maven/**/*")
    if not any(miuix_stage.rglob("*.aar")):
        if miuix_out is None:
            raise SystemExit("Missing remote Miuix artifacts")
        shutil.copytree(miuix_out / "artifacts/build/hyperkit-maven", miuix_stage, dirs_exist_ok=True)
    shutil.copytree(miuix_stage / "top/yukonga/miuix/kmp", MAVEN_DIR / "top/yukonga/miuix/kmp", dirs_exist_ok=True)
    for ext in ("*.md5", "*.sha1", "*.sha256", "*.sha512", "maven-metadata.xml*", "*-javadoc.jar"):
        for p in (MAVEN_DIR / "top/yukonga/miuix/kmp").rglob(ext):
            p.unlink()
    for module in MIUIX_MODULES:
        write_miuix_root_redirect(MAVEN_DIR, module, MIUIX_VERSION)

    # 2. Run Miuix navigation and GlassTopAppBar regression tests
    run_gradle(
        MIUIX_DIR,
        [":miuix-glass:desktopTest", "--tests", "top.yukonga.miuix.kmp.glass.GlassTopAppBar*", ":miuix-nav:desktopTest"],
    )

    # 3. Run HyperKit tests and publish HyperKit artifacts
    hk_tasks = [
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
    hk_out = run_gradle(ROOT, hk_tasks, f"{MAVEN_DIR.relative_to(ROOT)}/**/*")
    if not any((MAVEN_DIR / "dev/hyperkit").rglob("*.aar")):
        if hk_out is None:
            raise SystemExit("Missing remote HyperKit artifacts")
        shutil.copytree(hk_out / "artifacts" / MAVEN_DIR.relative_to(ROOT) / "dev/hyperkit", MAVEN_DIR / "dev/hyperkit", dirs_exist_ok=True)

    for module in MODULES:
        base = MAVEN_DIR / "dev/hyperkit" / module / VERSION
        for suffix in (".aar", "-sources.jar", ".pom", ".module"):
            if not (base / f"{module}-{VERSION}{suffix}").is_file():
                raise SystemExit(f"Missing {module} {VERSION} {suffix}")

    for module in MIUIX_MODULES:
        root_base = MAVEN_DIR / "top/yukonga/miuix/kmp" / module / MIUIX_VERSION
        android_base = MAVEN_DIR / "top/yukonga/miuix/kmp" / f"{module}-android" / MIUIX_VERSION
        for suffix in (".pom", ".module"):
            if not (root_base / f"{module}-{MIUIX_VERSION}{suffix}").is_file():
                raise SystemExit(f"Missing {module} {MIUIX_VERSION} {suffix}")
        for suffix in (".aar", ".pom", ".module"):
            if not (android_base / f"{module}-android-{MIUIX_VERSION}{suffix}").is_file():
                raise SystemExit(f"Missing {module}-android {MIUIX_VERSION} {suffix}")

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
        "miuixVersion": MIUIX_VERSION,
        "miuixGroupId": "top.yukonga.miuix.kmp",
        "miuixArtifacts": MIUIX_MODULES,
        "files": files,
    }
    manifest_path = RELEASE_DIR / "release.json"
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Packed HyperKit {VERSION} + patched Miuix {MIUIX_VERSION} ({len(files)} files) into {RELEASE_DIR}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
