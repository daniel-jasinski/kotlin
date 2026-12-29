// K2: argument type mismatch: actual type is 'Collection<String?>', but 'Collection<out String>' was expected.
fun f(s: Collection<String>, c: Collection<String?>) { if (s is java.util.LinkedHashSet) s.addAll(c) }
