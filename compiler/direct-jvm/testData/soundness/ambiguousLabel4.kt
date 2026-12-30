// K2: ambiguous label.
fun String.foo() { fun Int.foo() { val z: Int = this@foo } }
