package cat.mona.kittin.test

import cat.mona.kittin.Accessor
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.PlayerEnderChestContainer

class Test {

    fun Player.test() {
        //this.enderChest = this.enderChestInventory
        //this.enderChest.forEach {
        //    println(it)
        //}
//
        //Player.DATA_PLAYER_ABSORPTION_ID
    }

}

@Accessor
external var Player.enderChestInventory: PlayerEnderChestContainer

@Accessor
external companion val Player.DATA_PLAYER_ABSORPTION_ID: EntityDataAccessor<Float>

