// OPTIONS: -progressive
// ACCEPTED: nothing that will be an error
fun x() = "".javaClass
fun y() = String::class.java
fun f(m: java.util.concurrent.ConcurrentHashMap<String, String>) { m.put("a", "b"); println(m["a"]) }
// REFUSED: reference to javaClass
val r = String::javaClass
// REFUSED: bound reference to javaClass
val r = "a"::javaClass
