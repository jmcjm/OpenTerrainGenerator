plugins {
    id("platform-conventions")
    id("com.gradleup.shadow")
    id("architectury-plugin")
    id("dev.architectury.loom-no-remap")
}

repositories {
    maven {
        name = "Ladysnake Mods"
        url = uri("https://maven.ladysnake.org/releases")
    }
}

architectury {
    platformSetupLoomIde()
    fabric()
}

val otg: Configuration = configurations.create("otg")
configurations {
    implementation {
        extendsFrom(otg)
    }
}

dependencies {
    implementation("net.fabricmc:fabric-loader:${project.property("fabric_loader_version")}")
    api("net.fabricmc.fabric-api:fabric-api:${project.property("fabric_api_version")}")

    minecraft("com.mojang:minecraft:${project.property("minecraft_version")}")

    otg(project(":common:common-core"))
    otg(project(":platforms:shared")) { isTransitive = false }

    otg("com.github.ben-manes.caffeine:caffeine:3.1.8")

    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")

    // Cardinal Components API for player portal state tracking
    implementation("org.ladysnake.cardinal-components-api:cardinal-components-base:${project.property("cardinal_components_version")}")
    implementation("org.ladysnake.cardinal-components-api:cardinal-components-entity:${project.property("cardinal_components_version")}")
}

loom {
    accessWidenerPath = file("src/main/resources/META-INF/otg.accesswidener")
    splitEnvironmentSourceSets()
}

tasks {
    processResources {
        inputs.property("version", project.property("otg_version"))
        inputs.property("minecraft_version", project.property("minecraft_version"))
        inputs.property("fabric_loader_version", project.property("fabric_loader_version"))

        filesMatching("fabric.mod.json") {
            val map = mapOf(
                "version" to inputs.properties["version"].toString(),
                "minecraft_version" to inputs.properties["minecraft_version"].toString(),
                "fabric_loader_version" to inputs.properties["fabric_loader_version"].toString(),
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
            // shared excluded from dep filter — included via Fabric-transformed jar below
            include(dependency("com.github.ben-manes.caffeine:caffeine"))
        }
        // The Architectury production transform writes shared classes byte-identical to the
        // NeoForge-transformed copy, so the Forgix merge deduplicates them instead of
        // duplicating every shared class (and the shared mixin config) per loader.
        dependsOn(":platforms:shared:transformProductionFabric")
        from(zipTree(project(":platforms:shared").tasks.named("transformProductionFabric").map { it.outputs.files.singleFile }))
        // Shadow packs only the main source set; splitEnvironmentSourceSets() puts the client entrypoint in "client".
        from(sourceSets["client"].output)
        relocate("com.github.benmanes.caffeine", "com.pg85.otg.dependency.caffeine")
        exclude("architectury.common.json")
        configurations = listOf(otg)
        archiveClassifier.set("all")
    }

    sourcesJar {
        //val commonSources = project(":platforms:shared").tasks.sourcesJar
        //def sharedSources = project(":platforms:shared").sourcesJar
        //dependsOn commonSources, sharedSources
        //from(commonSources.get().archiveFile.map { zipTree(it) })
        //from sharedSources.archiveFile.map { zipTree(it) }
    }
}

otgPlatform {
    productionJar.set(tasks.shadowJar.flatMap { it.archiveFile })
}