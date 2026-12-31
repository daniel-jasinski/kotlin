package forms.ac1
@RequiresOptIn annotation class Fragile
@Fragile interface Raw<T> { val value: T; fun next(): T; operator fun get(i: Int) = i }
@OptIn(Fragile::class) interface Safe<T> : Raw<List<T>>
fun use(s: Safe<Int>) = s.value.size + s.next().size + s[4]
