package cat.mona.kittin.idea

import com.intellij.openapi.project.Project
import org.jetbrains.kotlin.idea.fir.extensions.KotlinBundledFirCompilerPluginProvider
import org.jetbrains.kotlin.idea.fir.extensions.KotlinK2BundledCompilerPlugins
import java.nio.file.Path

@Suppress("JetBrainsInternalApiUsage", "UnstableApiUsage")
class FirCompilerPluginProvider : KotlinBundledFirCompilerPluginProvider {

    override fun provideBundledPluginJar(project: Project, userSuppliedPluginJar: Path): Path? {
        if (userSuppliedPluginJar.toString().contains("kittin")) {

            val version = KotlinK2BundledCompilerPlugins::class.java.classLoader
                .getResourceAsStream("META-INF/compiler.version")?.use { stream ->
                    stream.readAllBytes().decodeToString()
                }?.trim() ?: error("Kotlin version file not found")

            return userSuppliedPluginJar
        }
        return null
    }
}