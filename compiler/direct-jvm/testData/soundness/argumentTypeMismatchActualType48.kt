// K2: argument type mismatch: actual type is 'Collection<String?>', but 'Collection<out String>' was expected.
fun f(s: java.util.LinkedHashSet<String>, c: Collection<String?>) { s.addAll(c) }
