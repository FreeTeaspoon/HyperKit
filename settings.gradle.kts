pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HyperKit"

val miuixSource = file("third_party/miuix")
val miuixPatch = file("third_party/patches/miuix-hyperkit.patch")
val miuixRevision = "5c732e1181e5d7d1d19b36fcd1c93fdc6cc5014e"
val manifestFile = file("third_party/miuix-source.sha256")

fun verifyPatchedMiuix(): String? {
    if (!miuixSource.isDirectory || !manifestFile.isFile) return "Missing third_party/miuix or manifest"
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    for (line in manifestFile.readLines()) {
        if (line.isBlank()) continue
        val expected = line.substringBefore("  ")
        val path = line.substringAfter("  ")
        val target = miuixSource.resolve(path)
        if (!target.isFile) return "Missing patched Miuix source: $path"
        val actual = digest.digest(target.readBytes()).joinToString("") { "%02x".format(it) }
        if (actual != expected) return "Patched Miuix hash mismatch for $path"
    }
    return null
}

if (miuixSource.isDirectory && manifestFile.isFile) {
    var mismatch = verifyPatchedMiuix()
    if (mismatch != null && miuixSource.resolve(".git").exists() && miuixPatch.isFile) {
        fun miuixGit(vararg args: String): Pair<Int, String> {
            val process = ProcessBuilder(listOf("git", "-C", miuixSource.absolutePath) + args)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            return process.waitFor() to output
        }
        val head = miuixGit("rev-parse", "HEAD").second
        check(head == miuixRevision) {
            "third_party/miuix must be at $miuixRevision, found $head"
        }
        if (miuixGit("apply", "--reverse", "--check", miuixPatch.absolutePath).first != 0) {
            val checkPatch = miuixGit("apply", "--check", miuixPatch.absolutePath)
            check(checkPatch.first == 0) {
                "Miuix patch conflicts with local changes. Reconcile third_party/patches/miuix-hyperkit.patch.\n${checkPatch.second}"
            }
            val applied = miuixGit("apply", miuixPatch.absolutePath)
            check(applied.first == 0) { "Failed to apply miuix-hyperkit.patch:\n${applied.second}" }
        }
        mismatch = verifyPatchedMiuix()
    }
    check(mismatch == null) { mismatch!! }
    includeBuild("third_party/miuix") {
        dependencySubstitution {
            listOf("core", "ui", "preference", "material", "blur", "glass", "squircle", "icons-symbol", "nav").forEach { name ->
                substitute(module("top.yukonga.miuix.kmp:miuix-$name")).using(project(":miuix-$name"))
                substitute(module("top.yukonga.miuix.kmp:miuix-$name-android")).using(project(":miuix-$name"))
            }
        }
    }
}

include(":hyperos-ui-motion")
include(":hyperos-ui-core")
include(":hyperos-ui-mod")
include(":hyperos-ui-lint")
include(":hyperos-ui-test")
include(":hyperos-ui-screens")
include(":demo")
