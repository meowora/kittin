package cat.mona.kittin.test

import cat.mona.kittin.Accessor
import cat.mona.kittin.InjectedProperty
import cat.mona.kittin.Invoker
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.PlayerEnderChestContainer
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty0
import kotlin.reflect.KProperty


@Accessor("enderChestInventory")
external var Player.enderChest: PlayerEnderChestContainer

@Accessor
external companion val Player.DATA_PLAYER_ABSORPTION_ID: EntityDataAccessor<Float>

@Invoker
external fun Player.turtleHelmetTick()

@Invoker
context(entity: Entity)
external fun Player.touch()

@Invoker
context(entity: Entity)
external fun Player.attackVisualEffects(
    criticalAttack: Boolean,
    sweepAttack: Boolean,
    fullStrengthAttack: Boolean,
    stabAttack: Boolean,
    magicBoost: Float,
)

@InjectedProperty
external var Player.meow: String by TestProvider {
    ""
}

data class TestProvider<Owner, Value>(
    val init: (Owner) -> Value
) : ReadWriteProperty<Owner, Value> {
    private object UNINITIALIED_VALUE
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