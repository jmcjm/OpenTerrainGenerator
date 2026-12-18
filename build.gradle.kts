import groovy.json.JsonSlurper
import java.util.zip.ZipFile

plugins {
    id("parent-logic")
    id ("architectury-plugin") version "3.5.170" apply false
    id ("dev.architectury.loom") version "1.17.495" apply false
    id ("dev.architectury.loom-no-remap") version "1.17.495" apply false
    id ("maven-publish")
    id ("io.github.pacifistmc.forgix") version "2.0.0"
}

defaultTasks = arrayListOf("build", "publishToMavenLocal")

val ignored = listOf("common", "platforms")

subprojects {
    if (!ignored.contains(project.name)) {
        apply(plugin = "base-conventions")
    }
}

version = project.property("otg_version").toString()
group = project.property("otg_group").toString()

listOf(
    project(":platforms:shared"),
    project(":platforms:fabric"),
    project(":platforms:neoforge"),
).forEach { proj ->
    proj.afterEvaluate {
        proj.tasks.withType<JavaCompile>() {
            options.compilerArgs.add("-Xmaxerrs")
            options.compilerArgs.add("5000")
        }
    }
}

// ---------------------------------------------------------------------------
// Single dual-loader jar: Forgix merges the Fabric and NeoForge production jars
// (shadowJar) into build/distributions/otg-<version>.jar, which runs as-is on
// either loader. Files that differ between the inputs are renamed per loader
// (<Name>_fabric / <Name>_neoforge) with every reference rewritten; identical
// files are stored once. Both platforms take platforms/shared through the
// Architectury production transform, so almost all shared code is byte-identical
// in both inputs and is stored only once.
// ---------------------------------------------------------------------------
val otgBuild = project.property("otg_build").toString()

forgix {
    silence.set(true)
    archiveBaseName.set(project.property("archive_base_name").toString())
    archiveVersion.set(project.property("otg_version").toString() + if (otgBuild.isEmpty()) "" else "-$otgBuild")
    archiveClassifier.set("")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

// The platform production jars are only known once the platform projects are evaluated.
gradle.projectsEvaluated {
    forgix {
        fabric {
            inputJar.set(project(":platforms:fabric").extensions.getByType<OTGPlatformExtension>().productionJar)
        }
        neoforge {
            inputJar.set(project(":platforms:neoforge").extensions.getByType<OTGPlatformExtension>().productionJar)
        }
    }
}

// Forgix applies the java plugin to the root project; its (empty) jar is not a deliverable.
tasks.named("jar") { enabled = false }

val mergeJars = tasks.named("mergeJars") {
    dependsOn(":platforms:fabric:shadowJar", ":platforms:neoforge:shadowJar")
}

// Guards the merge result. Forgix renames shared classes whose bytes differ between the
// inputs to <Name>_<loader>, splits the shared mixin configs per loader and rewrites their
// class lists and the loader metadata; a mixin config entry that resolves to no class would
// fail at boot. Shared mixins must also compile to a single top-level class (no enum switches,
// anonymous or local classes): Forgix appends the loader suffix after the '$' separator of a
// nested class, which breaks Mixin's handling of mixin inner classes at runtime.
val verifyMergedJar = tasks.register("verifyMergedJar") {
    val merged = mergeJars.map { (it as org.gradle.jvm.tasks.Jar).archiveFile.get().asFile }
    inputs.file(merged)
    doLast {
        ZipFile(merged.get()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            val required = listOf("fabric.mod.json", "META-INF/neoforge.mods.toml", "otg-fabric.mixins.json", "otg-neoforge.mixins.json")
            val missing = required.filterNot { it in names }
            if (missing.isNotEmpty()) error("Merged jar is missing $missing")

            val mixinConfigs = names.filter { Regex("""[^/]+\.mixins(_[a-z]+)?\.json""").matches(it) }
            val problems = mutableListOf<String>()
            for (cfgName in mixinConfigs) {
                @Suppress("UNCHECKED_CAST")
                val cfg = JsonSlurper().parse(zip.getInputStream(zip.getEntry(cfgName))) as Map<String, Any?>
                val pkgDir = (cfg["package"] as String).trimEnd('.').replace('.', '/')
                if (cfgName.startsWith("otg-shared")) {
                    names.filter { it.startsWith("$pkgDir/") && it.endsWith(".class") && it.contains('$') }
                        .forEach { problems += "nested class in shared mixin package: $it" }
                }
                for (key in listOf("mixins", "client", "server")) {
                    (cfg[key] as? List<*>)?.forEach { entry ->
                        val cls = "$pkgDir/${entry.toString().replace('.', '/')}.class"
                        if (cls !in names) problems += "$cfgName: $key entry $entry resolves to no class"
                    }
                }
            }
            val referenced = Regex("""otg[a-z-]*\.mixins(_[a-z]+)?\.json""").let { re ->
                listOf("fabric.mod.json", "META-INF/neoforge.mods.toml").flatMap { meta ->
                    re.findAll(zip.getInputStream(zip.getEntry(meta)).readBytes().decodeToString()).map { it.value }.toList()
                }
            }
            referenced.filterNot { it in names }.forEach { problems += "loader metadata references missing $it" }
            if (problems.isNotEmpty()) error("Merged jar failed verification:\n  " + problems.distinct().joinToString("\n  "))
            logger.lifecycle("verifyMergedJar: ${mixinConfigs.size} mixin configs and ${referenced.size} metadata references verified in ${merged.get().name}")
        }
    }
}
mergeJars.configure { finalizedBy(verifyMergedJar) }

tasks.named("build") {
    dependsOn(mergeJars)
}
