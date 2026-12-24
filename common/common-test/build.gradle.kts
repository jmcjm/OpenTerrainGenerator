description = "Test fixtures: loads presets without Minecraft. Not shipped."

dependencies {
    implementation(project(":common:common-core"))
    implementation(project(":common:common-util"))

    // Provided by Minecraft in the game
    implementation("it.unimi.dsi:fastutil:8.5.12")
    implementation("com.google.guava:guava:32.1.3-jre")
    implementation("com.github.ben-manes.caffeine:caffeine:3.1.8")
}
