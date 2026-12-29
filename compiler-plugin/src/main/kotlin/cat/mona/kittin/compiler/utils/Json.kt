package cat.mona.kittin.compiler.utils

interface JsonElement {
    context(builder: StringBuilder)
    fun append(depth: Int)

    fun print(): String {
        val builder = StringBuilder()
        context(builder) {
            append(0)
        }
        return builder.toString()
    }
}

data class JsonPrimitive(val value: Any) : JsonElement {
    context(builder: StringBuilder)
    override fun append(depth: Int) {
        when (value) {
            is Number -> builder.append(value.toString())
            is String -> builder.append('"').append(value).append('"')
            is Boolean -> builder.append(value.toString())
            else -> {}
        }
    }
}

const val SPACING = "  "

data class JsonObject(val map: MutableMap<String, JsonElement> = mutableMapOf()) : JsonElement, MutableMap<String, JsonElement> by map {

    companion object {
        inline operator fun invoke(init: JsonObjectBuilder.() -> Unit) = JsonObjectBuilder(JsonObject()).apply(init).tag
    }

    context(builder: StringBuilder)
    override fun append(depth: Int) {
        builder.append("{")
        val depth = depth + 1
        map.entries.forEachIndexed { index, [string, element] ->
            builder.appendLine()
            builder.append(SPACING.repeat(depth)).append('"').append(string).append('"').append(": ")
            element.append(depth)
            if (index + 1 != map.entries.size) builder.append(",")
        }
        if (map.entries.isEmpty()) {
            builder.append("}")
        } else {
            builder.appendLine().append(SPACING.repeat(depth - 1)).append("}")
        }
    }

    operator fun set(key: String, value: Byte) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: Short) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: Int) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: Long) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: Float) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: Double) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: String) = this.put(key, JsonPrimitive(value))
    operator fun set(key: String, value: Boolean) = this.put(key, JsonPrimitive(value))

}
data class JsonArray(val map: MutableList<JsonElement> = mutableListOf()) : JsonElement, MutableList<JsonElement> by map {
    companion object {
        operator fun <T : Any> invoke(list: Collection<T>) = JsonArray(list.map(::JsonPrimitive).toMutableList())
    }

    context(builder: StringBuilder)
    override fun append(depth: Int) {
        builder.append("[")
        val depth = depth + 1
        map.forEachIndexed { index, element ->
            builder.appendLine()
            builder.append(SPACING.repeat(depth))
            element.append(depth)
            if (index + 1 != map.size) builder.append(",")
        }
        if (map.isEmpty()) {
            builder.append("]")
        } else {
            builder.appendLine().append(SPACING.repeat(depth - 1)).append("]")
        }
    }

    operator fun plusAssign(value: Byte): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: Short): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: Int): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: Long): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: Float): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: Double): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: String): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: Boolean): Unit = this.add(JsonPrimitive(value)).let {}
    operator fun plusAssign(value: JsonElement): Unit = this.add(value).let {}

}

data class JsonObjectBuilder(val tag: JsonObject) {
    companion object {
        inline operator fun invoke(init: JsonObjectBuilder.() -> Unit) = JsonObjectBuilder(JsonObject()).apply(init).tag
    }

    operator fun String.invoke(value: Byte) = apply { tag[this] = value }
    operator fun String.invoke(value: Short) = apply { tag[this] = value }
    operator fun String.invoke(value: Int) = apply { tag[this] = value }
    operator fun String.invoke(value: Long) = apply { tag[this] = value }
    operator fun String.invoke(value: Float) = apply { tag[this] = value }
    operator fun String.invoke(value: Double) = apply { tag[this] = value }
    operator fun String.invoke(value: String) = apply { tag[this] = value }
    operator fun String.invoke(value: ByteArray) = apply { tag[this] = JsonArray(value.map(::JsonPrimitive).toMutableList()) }
    operator fun String.invoke(value: IntArray) = apply { tag[this] = JsonArray(value.map(::JsonPrimitive).toMutableList()) }
    operator fun String.invoke(value: LongArray) = apply { tag[this] = JsonArray(value.map(::JsonPrimitive).toMutableList()) }
    operator fun String.invoke(value: Boolean) = apply { tag[this] = value }
    operator fun String.invoke(value: JsonElement) = apply { tag[this] = value }

    inline operator fun String.invoke(init: JsonObjectBuilder.() -> Unit) = apply {
        tag.put(this, JsonObjectBuilder(init))
    }

    operator fun String.get(vararg value: Byte) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: Short) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: Int) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: Long) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: Float) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: Double) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: String) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }
    operator fun String.get(vararg value: ByteArray) = apply { tag.put(this, JsonArray().apply { value.forEach { this += JsonArray(it.map(::JsonPrimitive).toMutableList()) } }) }
    operator fun String.get(vararg value: IntArray) = apply { tag.put(this, JsonArray().apply { value.forEach { this += JsonArray(it.map(::JsonPrimitive).toMutableList()) } }) }
    operator fun String.get(vararg value: LongArray) = apply { tag.put(this, JsonArray().apply { value.forEach { this += JsonArray(it.map(::JsonPrimitive).toMutableList()) } }) }
    operator fun String.get(vararg value: Boolean) = apply { tag.put(this, JsonArray().apply { value.forEach { this += it } }) }

    @Suppress("NOTHING_TO_INLINE")
    inline operator fun String.get(vararg value: JsonObjectBuilder.() -> Unit) = apply {
        tag.put(
            this,
            JsonArray().apply {
                addAll(value.map(JsonObjectBuilder::invoke))
            },
        )
    }
}
