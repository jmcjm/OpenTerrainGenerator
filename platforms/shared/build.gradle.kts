plugins {
    id("com.gradleup.shadow")
    id("architectury-plugin")
    id("dev.architectury.loom-no-remap")
}

architectury {
    common("fabric", "neoforge")
}

val otg: Configuration = configurations.create("otg")

configurations {
    implementation {
        extendsFrom(otg)
    }
}

repositories {
    exclusiveContent {
        forRepository {
            maven("https://api.modrinth.com/maven") { name = "Modrinth" }
        }
        filter { includeGroup("maven.modrinth") }
    }
}

loom {
    accessWidenerPath = file("src/main/resources/bte-shared.accesswidener")
    splitEnvironmentSourceSets()
}

dependencies {
    implementation ("net.fabricmc:fabric-loader:${project.property("fabric_loader_version")}")

    minecraft ("com.mojang:minecraft:${project.property("minecraft_version")}")

    otg(project(":common:common-core"))

    compileOnly ("org.projectlombok:lombok:1.18.48")
    annotationProcessor ("org.projectlombok:lombok:1.18.48")

    // Distant Horizons 3.5.0 for 26.4.1, one jar for Fabric and NeoForge. Never shipped with OTG and only used in
    // io.github.jmcjm.bte.shared.distanthorizons.
    compileOnly("maven.modrinth:distanthorizons:uKIztHql")

    testImplementation(project(":common:common-test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    // WorldEdit 7.4.7-beta-01, one jar for Fabric and NeoForge; WorldEditAdapterTest looks its adapters up
    testRuntimeOnly("maven.modrinth:worldedit:Fgorsc3u")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
}

sourceSets {
    test {
        compileClasspath += sourceSets["client"].output
        runtimeClasspath += sourceSets["client"].output
    }
}

tasks {
    test {
        useJUnitPlatform()
        // Minecraft classes write logs/ into the working directory
        val runDir = layout.buildDirectory.dir("test-run").get().asFile
        workingDir = runDir
        doFirst { runDir.mkdirs() }
        // The presets are read from disk, not from the classpath: a changed .bc reruns the test, while the
        // absolute path stays out of the cache key, so another checkout can reuse the result.
        jvmArgumentProviders.add(PresetResourcesArgument(rootProject.file(findProperty("otgResourcesDir") ?: "resources")))
    }

    shadowJar {
        dependencies {
            include(project(":common:common-annotation"))
            include(project(":common:common-util"))
            include(project(":common:common-customobject"))
            include(project(":common:common-generator"))
            include(project(":common:common-core"))
        }
        from(rootDir) {
            include("resources/**/*")
        }

        exclude("architectury.common.json")
        configurations = listOf(otg)
        archiveClassifier.set("deobf-all")
    }
}

class PresetResourcesArgument(
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) val resourcesDir: File
) : CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Dotg.resourcesDir=${resourcesDir.absolutePath}")
}
