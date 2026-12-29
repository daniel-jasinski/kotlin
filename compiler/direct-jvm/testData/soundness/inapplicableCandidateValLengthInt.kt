// K2: inapplicable candidate(s): val length: Int
fun t(f: suspend (String) -> Int) {}
fun f() { t(String::length) }
