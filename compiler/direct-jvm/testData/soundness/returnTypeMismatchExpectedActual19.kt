// K2: return type mismatch: expected 'KProperty0<MutableList<Int>>', actual 'KProperty0<List<Int>>'.
class C { val x: List<Int> field = mutableListOf<Int>(); fun f() = ::x; fun g(): kotlin.reflect.KProperty0<MutableList<Int>> = ::x }
