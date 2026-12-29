// K2: function 'getValue' of property delegate is expected to return 'Int', but returns 'Any?'.
fun f(a: Any): Int { class D { operator fun getValue(t: Any?, p: Any?): Any? = 1 }; val x: Int by D(); return x }
