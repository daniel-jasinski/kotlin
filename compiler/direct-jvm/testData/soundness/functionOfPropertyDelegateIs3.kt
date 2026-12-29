// K2: function 'getValue' of property delegate is expected to return 'Long', but returns 'Int'.
class D<T>(val v: T) { operator fun getValue(t: Any?, p: Any?): T = v }
fun f(): Long { val x: Long by D(1 as Int); return x }
