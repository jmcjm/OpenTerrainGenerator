description = "Core files of OpenTerrainGenerator"

dependencies {
    api(project(":common:common-util"))
    api(project(":common:common-customobject"))
    api(project(":common:common-generator"))

    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
    testImplementation(project(":common:common-test"))
}

tasks.test {
    useJUnitPlatform()
    workingDir = rootProject.projectDir
    // The cases PresetPackerTest shares with the test of the WorldPacker
    inputs.dir(rootProject.file("tools/worldpacker/testdata")).withPathSensitivity(PathSensitivity.RELATIVE)
}
