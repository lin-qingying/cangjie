import org.gradle.api.Project
import org.gradle.api.artifacts.repositories.MavenArtifactRepository

/** 普通工件和 IDE 完成契约共用发布位置及凭据规则。 */
fun MavenArtifactRepository.configureCangjieRepository(project: Project) {
    name = project.findProperty("cangjie.build.deploy-repo")?.toString()?.takeIf { it.isNotBlank() } ?: "cangjie"
    val deployUrl = project.findProperty("cangjie.build.deploy-url")?.toString()?.takeIf { it.isNotBlank() }
    val deployPath = project.findProperty("cangjie.build.deploy-path")?.toString()?.takeIf { it.isNotBlank() }
    setUrl(
        deployUrl ?: deployPath?.let { project.rootProject.file(it).toURI() }
            ?: project.rootProject.layout.buildDirectory
                .dir("repo")
                .get()
                .asFile
                .toURI(),
    )
    if (url.scheme != "file") {
        val username = project.findProperty("cangjie.build.deploy-username")?.toString()
        val password = project.findProperty("cangjie.build.deploy-password")?.toString()
        require(!username.isNullOrBlank() && !password.isNullOrBlank()) { "远端 Maven 发布需要用户名和凭据" }
        credentials {
            this.username = username
            this.password = password
        }
    }
}
