package cat.mona.kittin.test

import net.fabricmc.api.ClientModInitializer
import net.minecraft.world.entity.player.Player
import org.spongepowered.asm.mixin.MixinEnvironment

class TestEntrypoint : ClientModInitializer {
    init{
        println("")
    }
    var meow: String = "mrow"
    init{
        meow = ""
    }
    override fun onInitializeClient() {
        MixinEnvironment.getCurrentEnvironment().audit()
        println(Player.DATA_PLAYER_ABSORPTION_ID)
    }


    fun Player.test() {
        this.enderChest = this.enderChestInventory
        this.enderChestInventory.forEach {
            println(it)
        }
    }

}