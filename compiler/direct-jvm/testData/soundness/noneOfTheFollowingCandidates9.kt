// K2: none of the following candidates is applicable:
class A(val x: Int) { @Deprecated("", level = DeprecationLevel.HIDDEN) constructor() : this(1)
 constructor(s: String) : this() }
