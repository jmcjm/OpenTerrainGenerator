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
    project(":platforms:paper"),
).forEach { proj ->
    proj.afterEvaluate {
        proj.tasks.withType<JavaCompile>() {
            options.compilerArgs.add("-Xmaxerrs")
            options.compilerArgs.add("5000")
        }
    }
}

// Forgix merges the Fabric and NeoForge production jars into one jar that runs on either loader;
// files that differ between the inputs are renamed per loader (<Name>_fabric / <Name>_neoforge).
val otgBuild = project.property("otg_build").toString()

forgix {
    silence.set(true)
    archiveBaseName.set("${project.property("archive_base_name")}-neoforge-fabric")
    archiveVersion.set("${project.property("minecraft_version")}-${project.property("otg_version")}" + if (otgBuild.isEmpty()) "" else "-$otgBuild")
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

// A class named by the loader metadata (a Fabric entrypoint, a mixin or mixin plugin) that is not in the jar
// fails at boot, and only on the side that loads it. Shared mixins must compile to a single top-level class (no
// enum switches, anonymous or local classes): Forgix appends the loader suffix after the '$' of a nested class,
// which breaks Mixin's handling of mixin inner classes.
fun verifyOtgJar(jar: File): String {
    ZipFile(jar).use { zip ->
        val names = zip.entries().asSequence().map { it.name }.toSet()
        val required = listOf("fabric.mod.json", "META-INF/neoforge.mods.toml", "otg-fabric.mixins.json", "otg-neoforge.mixins.json")
        val missing = required.filterNot { it in names }
        if (missing.isNotEmpty()) error("${jar.name} is missing $missing")
        fun classFile(className: String) = className.substringBefore("::").replace('.', '/') + ".class"

        val problems = mutableListOf<String>()
        @Suppress("UNCHECKED_CAST")
        val fabricMod = JsonSlurper().parse(zip.getInputStream(zip.getEntry("fabric.mod.json"))) as Map<String, Any?>
        var entrypointCount = 0
        (fabricMod["entrypoints"] as? Map<*, *>)?.forEach { (kind, entries) ->
            (entries as List<*>).forEach { entry ->
                val className = (if (entry is Map<*, *>) entry["value"] else entry).toString()
                entrypointCount++
                if (classFile(className) !in names) problems += "fabric.mod.json: $kind entrypoint $className is not in the jar"
            }
        }

        val mixinConfigs = names.filter { Regex("""[^/]+\.mixins(_[a-z]+)?\.json""").matches(it) }
        for (cfgName in mixinConfigs) {
            @Suppress("UNCHECKED_CAST")
            val cfg = JsonSlurper().parse(zip.getInputStream(zip.getEntry(cfgName))) as Map<String, Any?>
            val pkg = (cfg["package"] as String).trimEnd('.')
            val pkgDir = pkg.replace('.', '/')
            if (cfgName.startsWith("otg-shared")) {
                names.filter { it.startsWith("$pkgDir/") && it.endsWith(".class") && it.contains('$') }
                    .forEach { problems += "nested class in shared mixin package: $it" }
            }
            for (key in listOf("mixins", "client", "server")) {
                (cfg[key] as? List<*>)?.forEach { entry ->
                    if (classFile("$pkg.$entry") !in names) problems += "$cfgName: $key entry $entry resolves to no class"
                }
            }
            (cfg["plugin"] as? String)?.let { plugin ->
                if (classFile(plugin) !in names) problems += "$cfgName: plugin $plugin is not in the jar"
            }
        }
        val referenced = Regex("""otg[a-z-]*\.mixins(_[a-z]+)?\.json""").let { re ->
            listOf("fabric.mod.json", "META-INF/neoforge.mods.toml").flatMap { meta ->
                re.findAll(zip.getInputStream(zip.getEntry(meta)).readBytes().decodeToString()).map { it.value }.toList()
            }
        }
        referenced.filterNot { it in names }.forEach { problems += "loader metadata references missing $it" }
        if (problems.isNotEmpty()) error("${jar.name} failed verification:\n  " + problems.distinct().joinToString("\n  "))
        return "$entrypointCount entrypoints, ${mixinConfigs.size} mixin configs and ${referenced.size} metadata references verified in ${jar.name}"
    }
}

val verifyMergedJar = tasks.register("verifyMergedJar") {
    val merged = mergeJars.map { (it as org.gradle.jvm.tasks.Jar).archiveFile.get().asFile }
    inputs.file(merged)
    doLast { logger.lifecycle("verifyMergedJar: " + verifyOtgJar(merged.get())) }
}

// Checks any built jar the same way: ./gradlew verifyJar -Pjar=/path/to/otg.jar
tasks.register("verifyJar") {
    val jar = providers.gradleProperty("jar")
    doLast { logger.lifecycle("verifyJar: " + verifyOtgJar(File(jar.get()))) }
}
mergeJars.configure { finalizedBy(verifyMergedJar) }

tasks.named("build") {
    dependsOn(mergeJars)
    // Paper loads plugins, not mods, so its jar is a second release artifact next to the merged one.
    dependsOn(":platforms:paper:copyPlatformJar")
}
