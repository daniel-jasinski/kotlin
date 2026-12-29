// K2: synchronizing on 'Int' is forbidden.
fun t(o: Int?) { if (o != null) synchronized(o) { } }
