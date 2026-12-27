@file:DependsOn("io.ktor:ktor-client-core-jvm:3.6.3")
@file:DependsOn("io.ktor:ktor-client-engine-defaults-jvm:3.6.2")

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.runBlocking
import org.w3c.dom.Document
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory


val client = HttpClient {

}

@Throws(Exception::class)
fun loadXMLFromString(xml: String): Document {
    val factory = DocumentBuilderFactory.newInstance()
    val builder = factory.newDocumentBuilder()
    return builder.parse(BufferedInputStream(ByteArrayInputStream(xml.toByteArray())))
}

val response = runBlocking {
    client.request("https://www.jetbrains.com/updates/updates.xml").bodyAsText()
}


val xml = loadXMLFromString(response)

fun NodeList.forEach(element: (Node) -> Unit) {
    repeat(length) {
        element(item(it))
    }
}

fun NodeList.toList(): List<Node> = buildList {
    repeat(length) {
        add(item(it))
    }
}

val map = mapOf(
    "IU-RELEASE-licensing-RELEASE" to "ultimate-stable",
    "IU-EAP-licensing-RELEASE" to "ultimate-eap",
    "IU-EAP-licensing-EAP" to "ultimate-dev",

    "IC-RELEASE-licensing-RELEASE" to "community-stable",
    "IC-EAP-licensing-RELEASE" to "community-eap",
    "IC-EAP-licensing-EAP" to "community-dev"
)

val perTypeVersions = mutableMapOf<String, MutableSet<String>>()

fun shouldLoad(version: String): Boolean {
    return version.startsWith("2025") || version.startsWith("2026")
}

xml.childNodes.toList().filterIsInstance<NodeList>().flatMap { it.toList() }.forEach {
    if (it.hasAttributes() && it.attributes.getNamedItem("name").nodeValue.contains("IntelliJ IDEA")) {
        it.childNodes.toList().forEach {
            if (it.nodeName != "channel") return@forEach
            val type = it.attributes.getNamedItem("id").nodeValue

            it.childNodes.forEach {
                if (it.nodeName != "build") return@forEach

                if (!shouldLoad(it.attributes.getNamedItem("version").nodeValue)) return@forEach
                val fullNumber = it.attributes.getNamedItem("fullNumber").nodeValue

                runBlocking {
                    val response = client.get("https://raw.githubusercontent.com/JetBrains/intellij-community/refs/tags/idea/$fullNumber/plugins/kotlin/util/project-model-updater/resources/model.properties")
                    val text = response.bodyAsText()
                    val kotlinVersion = Properties().apply {
                        this.load(ByteArrayInputStream(text.toByteArray()))
                    }["kotlincVersion"].toString()
                    if (kotlinVersion == "null") {
                        println("$type -> $fullNumber -> ${response.status}")
                        return@runBlocking
                    }

                    println("$type -> $fullNumber -> $kotlinVersion")
                    perTypeVersions.computeIfAbsent(type, ::mutableSetOf).add(kotlinVersion)
                }
            }
        }
    }
}
println()


perTypeVersions.flatMap { it.value }.distinct().forEach(::println)