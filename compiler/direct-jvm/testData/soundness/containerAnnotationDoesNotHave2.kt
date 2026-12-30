// K2: container annotation '/Jc' does not have a default value for 'x'.
annotation class Jc(val value: Array<Jr>, val x: Int)
@JvmRepeatable(Jc::class) annotation class Jr(val i: Int)
