package cat.mona.kittin

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

public fun <Owner, Value> kittinLazy(init: Owner.() -> Value): ReadWriteProperty<Owner, Value> = KittinLazy(init)

private object UNINITIALIED_VALUE
private data class KittinLazy<Owner, Value>(
    val init: (Owner) -> Value
) : ReadWriteProperty<Owner, Value> {
    var value: Any? = UNINITIALIED_VALUE

    override fun getValue(thisRef: Owner, property: KProperty<*>): Value {
        if (value == UNINITIALIED_VALUE) {
            return init(thisRef).also {
                value = it
            }
        }
        return value as Value
    }

    override fun setValue(thisRef: Owner, property: KProperty<*>, value: Value) {
        this.value = value
    }

}