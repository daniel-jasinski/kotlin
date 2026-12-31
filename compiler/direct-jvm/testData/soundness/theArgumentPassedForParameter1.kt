// K2: the argument passed for parameter 'name' must be a literal: it can be requested before constant expressions a
const val N = "nm"
class C { @JvmName(N) fun f() {}; @JvmName("x$N") fun g() {} }
