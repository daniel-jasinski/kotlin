// K2: type inference failed. The value of the type parameter 'K' must be mentioned in input types (argument types,
fun d(m: Map<String, String>) = m.getOrDefault(null, "")
