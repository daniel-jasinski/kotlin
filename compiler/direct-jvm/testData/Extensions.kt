package sample.order

fun Long.receiver(): Long = this
fun Long.afterReceiver(text: String, extra: Long): Long = extra
fun Long.afterReceiverText(text: String): String = text
fun Int.integerReceiver(): Int = this
fun String.textReceiver(): String = this
fun Long.reverseArguments(first: Long, second: Long): Long = pick(second = longIdentity(second), first = longIdentity(first))
fun extensions(n: Long, other: Long, text: String): Long = n.receiver().afterReceiver(text, other)
fun stringExtension(text: String): String = text.textReceiver()
