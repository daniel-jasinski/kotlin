// K2: this annotation is not applicable to target 'typealias'. Applicable targets: class, annotation class, property, field, local variable, va...
@RequiresOptIn(level = RequiresOptIn.Level.ERROR) annotation class K1
@K1 typealias TA = String
@OptIn(K1::class) fun f(t: TA) = t
fun box() = f("OK")
