// K2: none of the following candidates is applicable:
class C { class D { @Deprecated("x", level = DeprecationLevel.HIDDEN) fun toString(x: Int) = 1; fun f() = toString(1) } }
