// K2: this annotation is not applicable to target 'value parameter'. Applicable targets: class, function, property,
class C(@Deprecated("x", level = DeprecationLevel.ERROR) a: Int = 1, val b: Int = 2) { val q = a }
