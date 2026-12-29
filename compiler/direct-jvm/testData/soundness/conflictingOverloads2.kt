// K2: conflicting overloads
annotation class X(val a: Int = 1); class S(val x: Int) { constructor() : this(1) }; fun S() = 1
