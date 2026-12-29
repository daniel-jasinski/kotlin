// K2: argument type mismatch: actual type is 'Collection<String?>', but 'Collection<out String>' was expected.
fun f(s: LinkedHashSet<String>, c: Collection<String?>) { s.addAll(c) }
