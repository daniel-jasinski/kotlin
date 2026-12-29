// K2: synchronizing on 'Int' is forbidden.
fun t(x: Any) { synchronized(x) { }; if (x is Int) synchronized(x) { } }
