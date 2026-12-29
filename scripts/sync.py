#!/usr/bin/env python3
"""Check or synchronize a conventional single-app Kotlin DSL consumer with this release."""
import argparse
import json
from pathlib import Path
import re
import shutil
import tempfile
import xml.etree.ElementTree as ET

from install import ROOT, sha256_file, verify_release

RELEASE = ROOT / "artifacts/release"
COORDINATE = re.compile(r'"dev\.hyperkit:(hyperos-ui-[\w-]+):([^"]+)"')
PIN = re.compile(r'(?m)^(\s*val\s+(hyperKitVersion|hyperOsUiVersion)\s*=\s*")([\d.]+)(")')


def version(number):
    if not re.fullmatch(r'\d+\.\d+\.\d+', number):
        raise SystemExit(f"Expected a stable HyperKit version, got {number}")
    return tuple(map(int, number.split(".")))


def update_dependencies(source, manifest, screens):
    target = manifest["version"]
    pins = {m[2]: m[3] for m in PIN.finditer(source)}
    modules = set()
    used = set()

    def replace(match):
        module, ref = match.groups()
        if module not in manifest["artifacts"]:
            raise SystemExit(f"Unrecognized HyperKit artifact {module}")
        modules.add(module)
        if ref.startswith("$"):
            var = ref[1:].strip("{}")
            if var not in pins:
                raise SystemExit(f"Resolve the custom version expression {ref} before updating")
            used.add(var)
            ref = pins[var]
        if version(ref) > version(target):
            raise SystemExit(f"Refusing to downgrade {ref} to {target}")
        return match[0] if match[2].startswith("$") else f'"dev.hyperkit:{module}:{target}"'

    # Ignore commented examples. Only conventional declarations are safe to rewrite.
    source = "".join(COORDINATE.sub(replace, line) if not line.lstrip().startswith(("//", "*", "/*")) else line
                     for line in source.splitlines(keepends=True))
    source = PIN.sub(lambda m: m[1] + target + m[4] if m[2] in used else m[0], source)
    needed = ["hyperos-ui-core"]
    if screens:
        needed.append("hyperos-ui-screens")
    missing = [m for m in needed if m not in modules]
    if missing:
        existing = re.search(r'(?m)^([ \t]*)implementation\("dev\.hyperkit:hyperos-ui-core:([^"]+)"\)', source)
        if existing:
            # Insert beside the active dependency, below any block-local version pin.
            position, indent, ref = existing.end(), existing[1], existing[2]
        else:
            block = list(re.finditer(r'(?m)^dependencies\s*\{', source))
            if len(block) != 1:
                raise SystemExit("Expected one app dependencies block or a direct core dependency")
            position, indent, ref = block[0].end(), "    ", target
        additions = "".join(f'\n{indent}implementation("dev.hyperkit:{m}:{ref}")' for m in missing)
        source = source[:position] + additions + source[position:]
    return source


def _component_block(group, module, ver, files_map, origin):
    prefix = group.replace(".", "/") + f"/{module}/{ver}/"
    entries = []
    for rel, meta in sorted(files_map.items()):
        if not rel.startswith(prefix):
            continue
        name = rel[len(prefix):]
        # Miuix KMP Android .module metadata declares files[].name as "<base>.aar"
        # while the Maven file URL is "<base>-android-<ver>.aar".
        if group == "top.yukonga.miuix.kmp" and module.endswith("-android") and name == f"{module}-{ver}.aar":
            entries.append((f"{module.removesuffix('-android')}.aar", meta["sha256"]))
        entries.append((name, meta["sha256"]))
    if not entries:
        return None
    lines = [f'      <component group="{group}" name="{module}" version="{ver}">']
    for name, digest in sorted(set(entries)):
        lines += [
            f'         <artifact name="{name}">',
            f'            <sha256 value="{digest}" origin="{origin}" />',
            '         </artifact>',
        ]
    return "\n".join(lines + ["      </component>"])


def verification(source, manifest):
    """Keep other groups, comments, trusted keys and unrelated whitespace byte-for-byte."""
    number = manifest["version"]
    groups = []
    for module in sorted(manifest["artifacts"]):
        block = _component_block("dev.hyperkit", module, number, manifest["files"], f"HyperKit {number}")
        if block:
            groups.append(block)
    miuix_ver = manifest.get("miuixVersion")
    miuix_group = manifest.get("miuixGroupId")
    if miuix_ver and miuix_group == "top.yukonga.miuix.kmp":
        miuix_names = []
        for m in sorted(manifest.get("miuixArtifacts", [])):
            miuix_names.extend([m, f"{m}-android"])
        for module in miuix_names:
            block = _component_block(miuix_group, module, miuix_ver, manifest["files"], f"HyperKit {number} Miuix {miuix_ver}")
            if block:
                groups.append(block)
        source = re.sub(
            rf'(?ms)^ *<component\s+group="top\.yukonga\.miuix\.kmp"[^>]*version="{re.escape(miuix_ver)}"[^>]*>.*?</component> *\n',
            '',
            source,
        )
    source = re.sub(r'(?ms)^ *<component\s+group="dev\.hyperkit"[^>]*>.*?</component> *\n', '', source)
    if source.count("</components>") != 1 or re.search(r'<component\b[^>]*group="dev\.hyperkit"', source):
        raise SystemExit("Custom verification metadata layout needs a manual integration")
    result = re.sub(r'(?m)^( *</components>)', lambda m: "\n".join(groups) + "\n" + m[1], source)
    parsed = ET.fromstring(result)
    if len(parsed.findall(".//{*}component[@group='dev.hyperkit']")) != len(manifest["artifacts"]):
        raise SystemExit("Could not update dependency verification safely")
    return result


def _managed_subtrees(manifest):
    subtrees = [Path("dev/hyperkit")]
    if manifest and manifest.get("miuixGroupId") == "top.yukonga.miuix.kmp":
        subtrees.append(Path("top/yukonga/miuix/kmp"))
    return subtrees


def sync(root, apply=False, screens=False):
    root = root.resolve()
    manifest = verify_release(RELEASE)
    target = manifest["version"]
    version(target)
    dest = root / "ui-packages"
    meta = dest / "hyperos-ui-release.json"
    maven = dest / "maven"
    group = maven / "dev/hyperkit"
    miuix_group = maven / "top/yukonga/miuix/kmp"
    settings = root / "settings.gradle.kts"
    app = root / "app/build.gradle.kts"
    hashes = root / "gradle/verification-metadata.xml"
    for path in (group, miuix_group, meta, dest / "HyperKit-LICENSE", dest / "HyperKit-NOTICE", settings, app, hashes):
        if path.resolve() != path:
            raise SystemExit(f"Refusing a linked installation path: {path}")
    if not app.is_file() or not settings.is_file():
        raise SystemExit("Expected an Android app module and Kotlin DSL settings")
    old = json.loads(meta.read_text()) if meta.exists() else None
    if old and (old.get("groupId") != "dev.hyperkit" or version(old["version"]) > version(target)):
        raise SystemExit("Unexpected installation or newer version. No files changed")
    old_subtrees = _managed_subtrees(old)
    if any((maven / sub).exists() for sub in old_subtrees):
        if not old:
            raise SystemExit("Unmanaged local repository. No files changed")
        actual = {}
        for sub in old_subtrees:
            base = maven / sub
            if base.exists():
                for p in base.rglob("*"):
                    if p.is_file():
                        actual[p.relative_to(maven).as_posix()] = sha256_file(p)
        if actual != {k: v["sha256"] for k, v in old["files"].items()}:
            raise SystemExit("Modified local HyperKit files. Inspect them before replacing the package")
    build = app.read_text()
    if not re.search(r'compose\s*=\s*true|org\.jetbrains\.kotlin\.plugin\.compose|plugins\.compose', build):
        raise SystemExit("Confirm Compose configuration before migrating this app")
    minimum = re.search(r"(?m)^\s*minSdk\s*=\s*(\d+)\b", build)
    if minimum is None or int(minimum[1]) < 33:
        raise SystemExit("Verify API 33+ support for Miuix Blur. Preserve the app's supported devices")
    catalog = root / "gradle/libs.versions.toml"
    if catalog.exists() and "dev.hyperkit" in catalog.read_text():
        raise SystemExit("Update the version catalog explicitly")
    if old and not COORDINATE.search(build):
        raise SystemExit("Locate the existing dependency declarations before upgrading")
    for other in root.glob("*/build.gradle.kts"):
        if other != app and "dev.hyperkit:" in other.read_text():
            raise SystemExit("Multiple modules use HyperKit. Align their dependency pins together")
    config = settings.read_text()
    if "ui-packages/maven" not in config:
        anchor = re.search(r'dependencyResolutionManagement\s*\{.*?\brepositories\s*\{', config, re.S)
        if not anchor:
            raise SystemExit("Expected dependencyResolutionManagement repositories")
        end = anchor.end()
        config = config[:end] + '\n        maven { url = uri(file("ui-packages/maven")) }\n' + config[end:]
    edits = {settings: config.encode(), app: update_dependencies(build, manifest, screens).encode(),
             meta: (RELEASE / "release.json").read_bytes()}
    if hashes.exists():
        edits[hashes] = verification(hashes.read_text(), manifest).encode()
    for name in ("LICENSE", "NOTICE"):
        edits[dest / ("HyperKit-" + name)] = (ROOT / name).read_bytes()
    changes = {path: data for path, data in edits.items() if not path.exists() or path.read_bytes() != data}
    new_subtrees = _managed_subtrees(manifest)
    bundle = not all((maven / sub).exists() for sub in new_subtrees) or old != manifest
    state = "install" if not old else "upgrade" if old["version"] != target else "repair" if changes or bundle else "current"
    print(f"{state}: {old['version'] if old else 'absent'} -> {target}")
    for path in changes:
        print(path.relative_to(root))
    if not apply or state == "current":
        return state
    # Prepare everything before replacing managed groups. Roll back on write errors.
    previous = {p: p.read_bytes() if p.exists() else None for p in changes}
    with tempfile.TemporaryDirectory(dir=root) as work:
        work_path = Path(work)
        backups = {}
        staged = {}
        if bundle:
            for i, sub in enumerate(new_subtrees):
                s = work_path / f"new_{i}"
                shutil.copytree(RELEASE / "maven" / sub, s)
                staged[sub] = s
                target_sub = maven / sub
                target_sub.parent.mkdir(parents=True, exist_ok=True)
                if target_sub.exists():
                    b = work_path / f"old_{i}"
                    target_sub.rename(b)
                    backups[sub] = b
        try:
            if bundle:
                for sub, s in staged.items():
                    s.rename(maven / sub)
            for path, data in changes.items():
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(data)
        except BaseException:
            if bundle:
                for sub in staged:
                    target_sub = maven / sub
                    if target_sub.exists():
                        shutil.rmtree(target_sub)
                    if sub in backups and backups[sub].exists():
                        backups[sub].rename(target_sub)
            for path, data in previous.items():
                if data is None:
                    path.unlink(missing_ok=True)
                else:
                    path.write_bytes(data)
            raise
    print("Installed. Migrate the affected call sites and verify the Android build.")
    return state


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", type=Path)
    parser.add_argument("--apply", action="store_true", help="Write the planned updates")
    parser.add_argument("--screens", action="store_true", help="Include the optional screens module")
    args = parser.parse_args()
    sync(args.target, args.apply, args.screens)
