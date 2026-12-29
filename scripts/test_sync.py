"""Exercise the public installer without modifying any developer checkout."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from sync import RELEASE, sync, update_dependencies


class ConsumerTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.app = self.root / "app/build.gradle.kts"
        self.app.parent.mkdir()
        self.app.write_text("android {\n minSdk = 33\n buildFeatures { compose = true }\n}\ndependencies {\n}\n")
        (self.root / "settings.gradle.kts").write_text(
            "dependencyResolutionManagement { repositories { google() } }\n")
        self.metadata = self.root / "gradle/verification-metadata.xml"
        self.metadata.parent.mkdir()
        self.metadata.write_text(
            '<verification-metadata xmlns="urn:example">\n   <components>\n'
            '      <component group="other" name="untouched" version="1"/>\n'
            '   </components>\n</verification-metadata>\n')
        self.manifest = json.loads((RELEASE / "release.json").read_text())

    def test_first_adoption_and_repeat(self):
        before = self.app.read_bytes()
        self.assertEqual("install", sync(self.root))
        self.assertEqual(self.app.read_bytes(), before)
        self.assertFalse((self.root / "ui-packages").exists())
        self.assertEqual("install", sync(self.root, True, True))
        self.assertEqual("current", sync(self.root, True, True))
        self.assertEqual(self.app.read_text().count("hyperos-ui-screens"), 1)
        self.assertIn('group="other"', self.metadata.read_text())
        self.assertIn("sha256", self.metadata.read_text())
        self.assertIn("ui-packages/maven", (self.root / "settings.gradle.kts").read_text())

    def test_update_named_and_literal_versions(self):
        source = '''val hyperOsUiVersion = "2.0.0"
dependencies {
    implementation("dev.hyperkit:hyperos-ui-core:$hyperOsUiVersion")
    androidTestImplementation("dev.hyperkit:hyperos-ui-test:2.0.0")
    implementation("org.sample:other:2.0.0")
}'''
        result = update_dependencies(source, self.manifest, False)
        self.assertEqual(result.count(self.manifest["version"]), 2)
        self.assertIn("org.sample:other:2.0.0", result)
        with self.assertRaises(SystemExit):
            update_dependencies(source.replace("2.0.0", "99.0.0"), self.manifest, False)

    def test_screens_follow_block_local_version(self):
        source = (
            'dependencies {\n    val hyperKitVersion = "2.0.0"\n'
            '    implementation("dev.hyperkit:hyperos-ui-core:$hyperKitVersion")\n}\n'
            'dependencies {\n    implementation("other:library:1.0")\n}\n'
        )
        result = update_dependencies(source, self.manifest, True)
        self.assertLess(result.index("val hyperKitVersion"), result.index("hyperos-ui-screens"))
        self.assertIn("hyperos-ui-screens:$hyperKitVersion", result)
        self.assertEqual(result, update_dependencies(result, self.manifest, True))

    def test_preserve_local_changes(self):
        sync(self.root, True)
        binary = next((self.root / "ui-packages").rglob("*.aar"))
        binary.write_bytes(b"local edits")
        with self.assertRaises(SystemExit):
            sync(self.root, True)
        self.assertEqual(binary.read_bytes(), b"local edits")

    def test_rollback(self):
        original = Path.write_bytes
        previous = self.app.read_text()

        def fail_once(path, contents):
            if path == self.app and b"hyperkit" in contents:
                raise OSError("simulated write failure")
            return original(path, contents)

        with patch.object(Path, "write_bytes", fail_once), self.assertRaises(OSError):
            sync(self.root, True)
        self.assertEqual(previous, self.app.read_text())
        self.assertFalse((self.root / "ui-packages/maven/dev/hyperkit").exists())

    def test_preserve_sdk(self):
        self.app.write_text(self.app.read_text().replace("33", "26"))
        with self.assertRaises(SystemExit):
            sync(self.root, True)
        self.assertFalse((self.root / "ui-packages").exists())

    def test_bundled_patched_miuix_metadata(self):
        from sync import verification
        manifest = {
            "version": "2.3.0",
            "artifacts": ["hyperos-ui-core"],
            "miuixGroupId": "top.yukonga.miuix.kmp",
            "miuixVersion": "0.9.5-rc06.1",
            "miuixArtifacts": ["miuix-ui"],
            "files": {
                "dev/hyperkit/hyperos-ui-core/2.3.0/hyperos-ui-core-2.3.0.aar": {"sha256": "a" * 64},
                "top/yukonga/miuix/kmp/miuix-ui/0.9.5-rc06.1/miuix-ui-0.9.5-rc06.1.pom": {"sha256": "b" * 64},
                "top/yukonga/miuix/kmp/miuix-ui-android/0.9.5-rc06.1/miuix-ui-android-0.9.5-rc06.1.aar": {"sha256": "c" * 64},
            },
        }
        updated = verification(self.metadata.read_text(), manifest)
        self.assertIn('group="dev.hyperkit" name="hyperos-ui-core" version="2.3.0"', updated)
        self.assertIn('group="top.yukonga.miuix.kmp" name="miuix-ui-android" version="0.9.5-rc06.1"', updated)
        self.assertIn('<artifact name="miuix-ui.aar">', updated)
        self.assertEqual(updated, verification(updated, manifest))


if __name__ == "__main__":
    unittest.main()
