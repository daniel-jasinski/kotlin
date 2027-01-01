package layers.plain3

class Plain(val text: String) { fun lines(): List<String> = text.lines().filter { it.isNotBlank() }.map { it.trim() } }
fun words(plain: Plain): Map<String, Int> = plain.lines().flatMap { it.split(' ') }.groupingBy { it }.eachCount()
fun longest(plain: Plain): String? = words(plain).keys.maxByOrNull { it.length }
fun table(plain: Plain): String = buildString { for ((word, count) in words(plain)) appendLine("$word: $count") }
fun squares(n: Int): List<Int> { val all = ArrayList<Int>(); for (i in 0 until n) { if (i % 2 == 0) all.add(i * i) else all.add(-i) }; return all.sortedDescending() }
