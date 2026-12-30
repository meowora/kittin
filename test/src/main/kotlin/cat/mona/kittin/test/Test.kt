package cat.mona.kittin.test

import cat.mona.kittin.Accessor
import cat.mona.kittin.InjectedProperty
import cat.mona.kittin.Invoker
import cat.mona.kittin.kittinLazy
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.PlayerEnderChestContainer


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
external var Player.meow: String by kittinLazy {
    this.stringUUID
}