package forms.nm14
fun g(m: MutableMap<Int, MutableList<String>>) { m.getOrPut(1, ::ArrayList).add("") }
