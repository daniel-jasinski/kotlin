// K2: synchronizing on 'V' is forbidden.
@JvmInline value class V(val x: Int)
fun t(v: V) { synchronized(v) { } }
