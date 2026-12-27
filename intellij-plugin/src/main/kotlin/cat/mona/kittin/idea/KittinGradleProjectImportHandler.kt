package cat.mona.kittin.idea

import com.intellij.openapi.externalSystem.model.DataNode
import com.intellij.openapi.externalSystem.model.project.ModuleData
import org.jetbrains.kotlin.idea.facet.KotlinFacet
import org.jetbrains.kotlin.idea.gradleJava.compilerPlugin.AbstractGradleImportHandler
import java.nio.file.Path

class KittinGradleProjectImportHandler : AbstractGradleImportHandler() {
    override val pluginJarsToReplaceRegex: List<Regex> get() = listOf()
    override val replacementJarFromPluginBundle: Path by lazy {
        TODO()
    }

    override fun importByModule(facet: KotlinFacet, moduleNode: DataNode<ModuleData>) {
        super.importByModule(facet, moduleNode)
    }
}