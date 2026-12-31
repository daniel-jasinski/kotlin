package forms.ac2
@RequiresOptIn annotation class Fragile
@Fragile interface Raw<T> { val value: T; fun next(): T; operator fun get(i: Int) = i }
fun box(z: Any): String {
    @OptIn(Fragile::class) val raw: Raw<List<Int>> = z as Raw<List<Int>>
    return if (@OptIn(Fragile::class) raw.next().sum() == 5) "OK" else "local opt-in"
}
