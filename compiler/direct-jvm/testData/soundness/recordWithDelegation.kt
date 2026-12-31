// K2: delegation is prohibited for '@JvmRecord' classes.
interface I { fun a() = 1 }
@JvmRecord data class A(val b: Int) : I by (object : I {})
