// K2: unsafe operator call on receiver of nullable type 'Int?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(m: java.util.concurrent.ConcurrentHashMap<String, Int>) { val r: Int = m.computeIfAbsent("a") { 1 }; m.compute("a") { k, v -> v + 1 } }
