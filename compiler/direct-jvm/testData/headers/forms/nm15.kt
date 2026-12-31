package forms.nm15
fun g(m: MutableMap<Int, List<String>>) { m.getOrPut(1, ::ArrayList).size }
