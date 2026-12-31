package forms.ac3
@RequiresOptIn annotation class Fragile
@Fragile interface Raw<T> { val value: T; fun next(): T; operator fun get(i: Int) = i }
@OptIn(Fragile::class) class I : Raw<Int> { override val value = 1; override fun next() = 1 }
