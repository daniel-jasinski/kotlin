// K2: function 'getValue' of property delegate is expected to return 'Long', but returns 'Int'.
class D(val v: Int) { operator fun getValue(t: Any?, p: Any?) = v }
class C { val x: Long by D(1) }
