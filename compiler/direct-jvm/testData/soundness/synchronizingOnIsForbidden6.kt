// K2: synchronizing on 'Int' is forbidden.
fun t(o: Int) { synchronized(lock = o) { } }
