plugins {
    id("platform-conventions")
    id("com.gradleup.shadow")
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.23"
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

val bte: Configuration = configurations.create("bte")
configurations {
    implementation {
        extendsFrom(bte)
    }
}

dependencies {
    paperweight.paperDevBundle(project.property("paper_dev_bundle_version").toString())

    bte(project(":common:common-core"))
    bte("com.github.ben-manes.caffeine:caffeine:3.1.8")
}

// Paper changes signatures of vanilla methods and a plugin has neither mixins nor access wideners, so the shared
// module is compiled again here, against the Paper server. The excluded classes are the ones that depend on
// that; this module has its own version of those the rest of the shared code uses, under the same name.
val sharedSources = tasks.register<Sync>("sharedSources") {
    from(project(":platforms:shared").file("src/main/java"))
    into(layout.buildDirectory.dir("generated/sources/shared"))
    exclude("io/github/jmcjm/bte/shared/mixin/**")
    exclude("io/github/jmcjm/bte/shared/platform/**")
    exclude("io/github/jmcjm/bte/shared/gamerules/GameRuleManager.java")
    exclude("io/github/jmcjm/bte/shared/dimensions/SharedDimensionHelper.java")
    exclude("io/github/jmcjm/bte/shared/registry/RegistryLoadHook.java")
    // Distant Horizons is a mod and does not run on Paper.
    exclude("io/github/jmcjm/bte/shared/distanthorizons/**")
    // Used by mixins only; Paper stops at an OTG world by itself.
    exclude("io/github/jmcjm/bte/shared/dimensions/OtgWorldCheck.java")
    // For distant terrain and the previews of the editor.
    exclude("io/github/jmcjm/bte/shared/gen/DetachedLevel.java")
}

sourceSets.main {
    java.srcDir(sharedSources)
}

tasks {
    processResources {
        val build = project.property("bte_build").toString()
        val properties = mapOf(
            "version" to project.property("bte_version").toString() + if (build.isEmpty()) "" else "-$build",
            "minecraft_version" to project.property("minecraft_version").toString(),
        )
        inputs.properties(properties)
        filesMatching("paper-plugin.yml") {
            expand(properties)
        }
    }

    shadowJar {
        dependencies {
            include(dependency("com.github.ben-manes.caffeine:caffeine"))
        }
        relocate("com.github.benmanes.caffeine", "io.github.jmcjm.bte.dependency.caffeine")
        configurations = listOf(bte)
        archiveClassifier.set("all")
    }
}

btePlatform {
    productionJar.set(tasks.shadowJar.flatMap { it.archiveFile })
}
