// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun f(l: List<String>) { println(l.joinToString(transform = String::trim)); println(l.map(String::trimEnd)); l.map(String::toRegex); l.map(String::split) }
