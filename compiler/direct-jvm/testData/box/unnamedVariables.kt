// WITH_STDLIB
val log = StringBuilder()
fun say(x: Any): Any { log.append(x); return x }

fun box(): String {
    val _ = say(1)
    val _ = say("a")
    val _: Any = say(2)
    for (_ in 1..2) say("l")
    when (val _ = say("w")) {
        is String -> say("s")
        else -> say("e")
    }
    run { val _ = say("r") }
    return if (log.toString() == "1a2llwsr") "OK" else log.toString()
}
