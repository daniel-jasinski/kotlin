// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types,
fun i(m: java.util.concurrent.ConcurrentHashMap<String, Int>) = m.getOrDefault(null, 1)
