// K2: context parameters on delegation operators are unsupported.
class D { context(a: Int) operator fun getValue(x: Any?, y: kotlin.reflect.KProperty<*>) = 1 }
