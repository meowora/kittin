package cat.mona.kittin.test

import cat.mona.kittin.KittinGenerated
import net.fabricmc.api.ClientModInitializer
import org.spongepowered.asm.mixin.MixinEnvironment

@KittinGenerated
class TestEntrypoint : ClientModInitializer {

    override fun onInitializeClient() {
        MixinEnvironment.getCurrentEnvironment().audit()
    }

}