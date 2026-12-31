package sample.shared

expect fun report(text: String)

fun check() = report("$platform: ${describe()}")
