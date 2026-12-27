import org.gradle.api.Project

/** `bte_version` in the order in which Fabric, NeoForge and Maven compare versions: `alpha-1.0` becomes `1.0-alpha`. */
fun Project.loaderVersion(): String =
    property("bte_version").toString().replace(Regex("^([a-z]+)-(.+)$"), "$2-$1")
