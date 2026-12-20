package cat.mona.testmod

import cat.mona.kittin.Accessor
import cat.mona.kittin.Dump
import cat.mona.kittin.Kittin
import cat.mona.kittin.Shadow
import cat.mona.kittin.kittinGenerated
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import java.util.function.Predicate


@Accessor("test")
fun String.test(): String = kittinGenerated()

@Kittin(String::class)
class Test : Predicate<String> {
    @Shadow("test")
    var test: String = ""

    internal fun String.mrow() {
        println(test)
    }

    internal var meow: String = ""

    @Inject(method = ["test"], at = [At("RETURN")])
    internal fun String.test() {

    }

    @Dump
    override fun test(t: String): Boolean {
        return true
    }
}
