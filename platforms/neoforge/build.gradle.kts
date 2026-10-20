plugins {
    id("platform-conventions")
    id("com.gradleup.shadow")
    id("architectury-plugin")
    id("dev.architectury.loom-no-remap")
}

// platforms/shared and common project source sets are referenced in loom.mods below
// (dev runs) — make sure those projects are configured first.
evaluationDependsOn(":platforms:shared")
evaluationDependsOn(":common:common-annotation")
evaluationDependsOn(":common:common-util")
evaluationDependsOn(":common:common-customobject")
evaluationDependsOn(":common:common-generator")
evaluationDependsOn(":common:common-core")

repositories {
    maven {
        name = "NeoForged"
        url = uri("https://maven.neoforged.net/releases")
    }
}

architectury {
    platformSetupLoomIde()
    neoForge()
}

val otg: Configuration = configurations.create("otg")
configurations {
    implementation {
        extendsFrom(otg)
    }
}

dependencies {
    "neoForge"("net.neoforged:neoforge:${project.property("neo_version")}")

    minecraft("com.mojang:minecraft:${project.property("minecraft_version")}")

    otg(project(":common:common-core"))
    otg(project(":platforms:shared"))

    // High-performance cache - bundled in JAR
    otg("com.github.ben-manes.caffeine:caffeine:3.1.8")
    // Dev runs: libraries bundled into the production shadowJar must be put on the game
    // module path explicitly (FML module isolation does not see plain classpath entries)
    "forgeRuntimeLibrary"("com.github.ben-manes.caffeine:caffeine:3.1.8")
    "forgeRuntimeLibrary"("com.fasterxml.jackson.core:jackson-annotations:2.17.1")
    "forgeRuntimeLibrary"("com.fasterxml.jackson.core:jackson-core:2.17.1")
    "forgeRuntimeLibrary"("com.fasterxml.jackson.core:jackson-databind:2.17.1")
    "forgeRuntimeLibrary"("com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.17.1")
    // jackson-module-jsonSchema deliberately NOT included: its module descriptor requires
    // validation.api (module name that no modern javax/jakarta artifact provides), which
    // breaks the boot module graph. Nothing on the server runtime path uses it.
    "forgeRuntimeLibrary"("org.yaml:snakeyaml:2.2")

    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")
}

loom {
    accessWidenerPath = file("src/main/resources/META-INF/otg.accesswidener")
    // NeoForge does NOT support splitEnvironmentSourceSets() — Architectury Loom 1.7
    // throws UnsupportedOperationException("Using Forge with split jars is not supported!")
    // in CompileConfiguration.java when extension.isForgeLike().
    // Client code from platforms/shared reaches NeoForge via transformProductionNeoForge.

    // Dev runs only: group platforms/shared classes+resources into mod `otg` so FML can
    // load the shared mixins (otg-shared.mixins.json) in runServer/runClient. Production
    // jars are unaffected (shared is merged via transformProductionNeoForge in shadowJar).
    mods {
        create("otg") {
            sourceSet(sourceSets.getByName("main"))
            val sharedSourceSets = project(":platforms:shared").extensions.getByType(SourceSetContainer::class.java)
            sourceSet(sharedSourceSets.getByName("main"))
            sourceSet(sharedSourceSets.getByName("client"))
            listOf(
                ":common:common-annotation",
                ":common:common-util",
                ":common:common-customobject",
                ":common:common-generator",
                ":common:common-core"
            ).forEach { path ->
                // Plain outputs instead of sourceSet(): Loom 1.17 resolves a foreign source set
                // through a loomExportedClasspath variant it adds to the owning project lazily,
                // after the common projects' variants have already been resolved.
                val ss = project(path).extensions.getByType(SourceSetContainer::class.java)
                modFiles.from(ss.getByName("main").output)
            }
        }
    }
}

tasks {
    processResources {
        inputs.property("version", project.property("otg_version"))
        inputs.property("minecraft_version", project.property("minecraft_version"))
        inputs.property("neo_version", project.property("neo_version"))

        filesMatching("META-INF/neoforge.mods.toml") {
            val map = mapOf(
                "version" to inputs.properties["version"].toString(),
                "minecraft_version" to inputs.properties["minecraft_version"].toString(),
                "neo_version" to inputs.properties["neo_version"].toString(),
            )
            expand(map)
        }
    }

    shadowJar {
        dependencies {
            include(project(":common:common-annotation"))
            include(project(":common:common-util"))
            include(project(":common:common-customobject"))
            include(project(":common:common-generator"))
            include(project(":common:common-core"))
            // shared excluded from dep filter — included via NeoForge-transformed jar below
            include(dependency("com.github.ben-manes.caffeine:caffeine"))
        }
        dependsOn(":platforms:shared:transformProductionNeoForge")
        from(zipTree(project(":platforms:shared").tasks.named("transformProductionNeoForge").map { it.outputs.files.singleFile }))
        relocate("com.github.benmanes.caffeine", "com.pg85.otg.dependency.caffeine")
        // FML 12 turns META-INF/services into module `provides` and rejects a provider class that
        // is not in the jar. Jackson is relocated, so its service files must be relocated too.
        mergeServiceFiles()
        exclude("architectury.common.json")
        configurations = listOf(otg)
        archiveClassifier.set("all")
    }
}

otgPlatform {
    productionJar.set(tasks.shadowJar.flatMap { it.archiveFile })
}
