plugins {
    // id("platform-conventions")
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

loom {
    accessWidenerPath = file("src/main/resources/otg-shared.accesswidener")
    splitEnvironmentSourceSets()
}

dependencies {
    implementation ("net.fabricmc:fabric-loader:${project.property("fabric_loader_version")}")
    //modApi "net.fabricmc.fabric-api:fabric-api:${rootProject.fabric_api_version}"
    // Remove the next line if you don"t want to depend on the API

    minecraft ("com.mojang:minecraft:${project.property("minecraft_version")}")

    otg(project(":common:common-core"))

    compileOnly ("org.projectlombok:lombok:1.18.48")
    annotationProcessor ("org.projectlombok:lombok:1.18.48")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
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