package forms.nm16
fun g(m: MutableMap<Int, MutableSet<String>>) { m.getOrPut(1, ::HashSet).add("") }
