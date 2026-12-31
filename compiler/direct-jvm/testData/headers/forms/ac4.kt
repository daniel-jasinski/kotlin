package forms.ac4
@RequiresOptIn annotation class Fragile
@Fragile interface Raw<T> { val value: T; fun next(): T }
fun box(z: Any): Int {
    @OptIn(Fragile::class) val raw: Raw<List<Int>> = z as Raw<List<Int>>
    @OptIn(Fragile::class) return raw.next().sum()
}
