package forms.nm27
tailrec fun scan(e: List<Any>, y: (Any) -> Unit) { if (e.isEmpty()) return; val p = e.mapNotNull { c -> if (c is String) { if (c.length > 1) null else { y(c); c } } else { c } }.flatMap { listOf(it) }; return scan(p, y) }
