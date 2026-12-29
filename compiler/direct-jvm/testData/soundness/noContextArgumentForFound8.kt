// K2: no context argument for 'c: String' found.
context(c: String) fun Int.tc(): String = c + this
context(s: String) fun ck(x: Int, y: Int = 2) = s.length + x + y
fun box() = 1.tc(c = "O") + ck(1, s = "K") + ck(s = "K", x = 3)
