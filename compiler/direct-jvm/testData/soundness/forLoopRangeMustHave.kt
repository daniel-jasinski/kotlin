// K2: for-loop range must have an 'iterator()' method.
fun f(x: Any??) { var t: Any?? = x; while (t.let { it != null && it !== "x" }) { if (t === "a") { for (i in t) { } } ; t = "b" } }
