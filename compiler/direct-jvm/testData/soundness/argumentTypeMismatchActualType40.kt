// K2: argument type mismatch: actual type is 'List<String?>', but 'Collection<out String>' was expected.
fun g(f: List<String?>, l: java.util.ArrayList<String>) { l.addAll(f) }
