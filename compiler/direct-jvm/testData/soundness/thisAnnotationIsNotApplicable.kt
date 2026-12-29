// K2: this annotation is not applicable to target 'typealias'. Applicable targets: class, annotation class, property, field, local variable, va...
@RequiresOptIn annotation class M
@M typealias T = Int
fun f(t: T) = 1
