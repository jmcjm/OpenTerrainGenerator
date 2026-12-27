import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty

abstract class BTEPlatformExtension(project: Project) {
    val productionJar: RegularFileProperty = project.objects.fileProperty()
}
