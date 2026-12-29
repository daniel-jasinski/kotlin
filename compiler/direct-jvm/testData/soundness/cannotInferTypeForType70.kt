// K2: cannot infer type for type parameter 'E'. Specify it explicitly.
fun bar(w: List<String>?, c: Boolean) { val h: Any = try { buildList { addAll(w!!) } } catch (t: Throwable) { throw t } }
