// K2: '@JvmField' has no effect on a private property.
class A(@JvmField private var b: String) { fun f() = b }
