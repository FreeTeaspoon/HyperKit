#!/usr/bin/env python3
"""Install or upgrade HyperKit (and bundled patched Miuix) Maven artifacts inside an Android project's ui-packages/maven/."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import sys

ROOT = Path(__file__).resolve().parent.parent


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def allowed_prefixes(manifest: dict) -> tuple[str, ...]:
    prefixes = ["dev/hyperkit/"]
    if manifest.get("miuixGroupId") == "top.yukonga.miuix.kmp":
        prefixes.append("top/yukonga/miuix/kmp/")
    return tuple(prefixes)


def verify_release(release_dir: Path) -> dict:
    manifest_path = release_dir / "release.json"
    if not manifest_path.is_file():
        raise SystemExit(f"Missing release manifest: {manifest_path}")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    maven_dir = release_dir / "maven"
    if manifest.get("groupId") != "dev.hyperkit" or not manifest.get("files"):
        raise SystemExit("Invalid HyperKit release manifest")
    actual_files = {p.relative_to(maven_dir).as_posix() for p in maven_dir.rglob("*") if p.is_file()}
    if actual_files != set(manifest["files"]):
        raise SystemExit("Maven repository contents differ from the manifest")
    prefixes = allowed_prefixes(manifest)
    for rel, meta in manifest["files"].items():
        if not rel.startswith(prefixes) or not (maven_dir / rel).resolve().is_relative_to(maven_dir.resolve()):
            raise SystemExit(f"Invalid artifact path: {rel}")
        target = maven_dir / rel
        if not target.is_file():
            raise SystemExit(f"Missing release file: {target}")
        actual = sha256_file(target)
        if actual != meta["sha256"]:
            raise SystemExit(f"SHA-256 mismatch for {rel}: expected {meta['sha256']}, got {actual}")
    return manifest


def ensure_settings_repo(project_dir: Path) -> bool:
    settings = project_dir / "settings.gradle.kts"
    if not settings.is_file():
        return False
    text = settings.read_text(encoding="utf-8")
    repo_line = 'maven { url = uri(file("ui-packages/maven")) }'
    if "ui-packages/maven" in text:
        return False
    marker = "repositories {"
    idx = text.find("dependencyResolutionManagement")
    if idx == -1:
        return False
    repo_idx = text.find(marker, idx)
    if repo_idx == -1:
        return False
    insert_at = repo_idx + len(marker)
    updated = text[:insert_at] + "\n        " + repo_line + "\n        " + text[insert_at:].lstrip()
    settings.write_text(updated, encoding="utf-8")
    return True


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", type=Path, help="Path to the Android project root")
    parser.add_argument(
        "--release-dir",
        type=Path,
        default=ROOT / "artifacts" / "release",
        help="Path to the packed release directory (defaults to artifacts/release)",
    )
    args = parser.parse_args()

    release_dir = args.release_dir.expanduser().resolve()
    project_dir = args.target.expanduser().resolve()
    if not project_dir.is_dir():
        raise SystemExit(f"Target directory does not exist: {project_dir}")

    manifest = verify_release(release_dir)
    dest_root = project_dir / "ui-packages"
    dest_maven = dest_root / "maven"
    managed_dirs = [dest_maven / "dev" / "hyperkit"]
    if manifest.get("miuixGroupId") == "top.yukonga.miuix.kmp":
        managed_dirs.append(dest_maven / "top" / "yukonga" / "miuix" / "kmp")
    for group_dir in managed_dirs:
        if not group_dir.resolve().is_relative_to(project_dir):
            raise SystemExit("Refusing to write outside the Android project")
        if group_dir.exists():
            if not (dest_root / "hyperos-ui-release.json").is_file():
                raise SystemExit(f"Existing managed repository {group_dir} has no installation manifest")
            shutil.rmtree(group_dir)
    dest_root.mkdir(parents=True, exist_ok=True)
    shutil.copytree(release_dir / "maven", dest_maven, dirs_exist_ok=True)
    for name in ("LICENSE", "NOTICE"):
        shutil.copy2(ROOT / name, dest_root / f"HyperKit-{name}")
    shutil.copy2(release_dir / "release.json", dest_root / "hyperos-ui-release.json")

    updated_settings = ensure_settings_repo(project_dir)
    version = manifest["version"]
    miuix_ver = manifest.get("miuixVersion")
    extra = f" + patched Miuix {miuix_ver}" if miuix_ver else ""
    print(f"Installed dev.hyperkit:hyperos-ui-*:{version}{extra} into {dest_maven}")
    if updated_settings:
        print(f"Added local Maven repository to {project_dir / 'settings.gradle.kts'}")
    print("Dependencies to add in app/build.gradle.kts:")
    print(f'    implementation("dev.hyperkit:hyperos-ui-core:{version}")')
    print(f'    // Optional: implementation("dev.hyperkit:hyperos-ui-mod:{version}")')
    print(f'    // Optional: androidTestImplementation("dev.hyperkit:hyperos-ui-test:{version}")')
    return 0


if __name__ == "__main__":
    sys.exit(main())
