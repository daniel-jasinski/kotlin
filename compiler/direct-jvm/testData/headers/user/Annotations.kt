package user

import java.io.IOException
import library.*

data class Props @Mark("c") @Trace constructor(@Mark("x") @Trace val x: String? = null, @param:Mark("y") val y: Int = 1, @property:Mark val z: Int = 2)
data class Again(@Mark("a") @field:Mark("f") val a: Int, @Trace val b: String) { constructor() : this(1, "") }
class NoArguments @Mark("c") constructor(@Mark("x") val x: String? = null) { constructor(a: Int = 1, @Mark b: Long = 2) : this("") }
class Overloads @Mark("c") @JvmOverloads constructor(@Mark("x") val x: String, val y: Int = 0, val z: Int = 1) {
    @Mark @JvmOverloads fun f(@Mark("p") a: Int, b: Int = 1) {}
}

interface Inherited {
    @get:Mark("g") val p: String get() = "p"
    @get:Mark var s: Int
        get() = 1
        set(v) {}
    @Mark fun q(@Mark("a") @Trace a: Int = 1): String = "q"
    @Deprecated("x") fun old() {}
}
class Inheritor : Inherited

// Class files have the arguments in the order of the parameters, the metadata as written.
annotation class Many(val a: String = "a", val b: Int = 1, val c: Array<String> = [], val d: Mark = Mark("d"))
annotation class Holder(val many: Many)
@Many(b = 2, a = "z") class Reordered(@Many(c = [], a = "z") val x: Int) { @field:Many(b = 1, a = "f") val y = 1 }
@Many(d = Mark("q"), c = ["x"], a = "z") fun reordered() {}
@Holder(Many(c = ["e"], b = 3, a = "k")) class Nested
@RequiresOptIn(level = RequiresOptIn.Level.WARNING, message = "m") annotation class Marker
@Deprecated(level = DeprecationLevel.WARNING, message = "m") class Old

@JvmInline value class Value(val c: Class<*>) {
    private fun <T : Annotation> find(): T? = null
    @PublishedApi internal fun <T : Annotation> open(): T? = find()
    inline fun <reified T : Annotation> reified(): T? = open()
    @Throws(IOException::class) fun f(@Mark("p") a: Int) {}
    @Deprecated("x") fun h() {}
    var k: Int
        @Mark get() = 1
        @Throws(IOException::class) set(@Mark("v") v) {}
}
