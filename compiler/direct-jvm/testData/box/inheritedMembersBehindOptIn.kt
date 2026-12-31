// WITH_STDLIB
@RequiresOptIn annotation class Fragile
@Fragile interface Raw<T> { val value: T; fun next(): T; operator fun get(i: Int) = i }
@OptIn(Fragile::class) interface Safe<T> : Raw<List<T>>
class Impl : Safe<Int> { override val value = listOf(1); override fun next() = listOf(2, 3) }

fun use(s: Safe<Int>) = s.value.size + s.next().size + s[4]

fun box(): String {
    if (use(Impl()) != 7) return "${use(Impl())}"
    @OptIn(Fragile::class) val raw: Raw<List<Int>> = Impl()
    return if (@OptIn(Fragile::class) raw.next().sum() == 5) "OK" else "local opt-in"
}
