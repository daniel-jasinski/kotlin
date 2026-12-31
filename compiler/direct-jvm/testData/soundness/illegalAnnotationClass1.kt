// K2: illegal annotation class 'X'.
@RequiresOptIn annotation class X
@X class Z
fun z() { class X; @X fun q() { println(Z()) }; println(1) }
