// K2: smart cast to 'Int' is impossible, because 'k' is a local variable that is mutated in a capturing closure.
fun box(): String { var f: String? = null; var r = ""
var k: Int? = 1; fun c(e: Any) { k = 2; k += 1; r += k + 1 }; c("a"); r += k
return "$r $f" }
