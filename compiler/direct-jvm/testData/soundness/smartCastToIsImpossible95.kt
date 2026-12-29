// K2: smart cast to 'String' is impossible, because 'x' is a local variable that is mutated in a capturing closure.
fun f(x: Int, y: Any?, z: Int) {}
fun t(s: String?) { var x: String? = s; if (x != null) f(x.length, run { x = "" }, x.length) }
fun box(): String { t("a"); return "OK" }
