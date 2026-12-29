// K2: synchronizing on 'UInt' is forbidden.
fun t(o: UInt) { synchronized(o) { } }
