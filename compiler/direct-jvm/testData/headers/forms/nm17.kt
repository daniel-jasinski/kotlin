package forms.nm17
fun g(m: MutableMap<Int, MutableSet<String>>) { m.getOrPut(1, ::LinkedHashSet).add(""); m.computeIfAbsent(1) { HashSet() } }
