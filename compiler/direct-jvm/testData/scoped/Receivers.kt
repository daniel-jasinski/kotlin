package sample.receivers

interface Sink<T> {
    operator fun T.unaryPlus(): Int
}

fun Sink<String>.count(text: String): Int = +text

fun measure(sink: Sink<String>, text: String): Int = with(sink) { +text }

fun combined(xs: Set<String>, ys: Set<String>): Set<String> = xs + ys

fun flatten(rows: List<List<String>>): List<String> = rows.flatMap { it }

fun sequence(rows: List<Sequence<String>>): List<String> = rows.flatMap { it }

fun shifted(value: String, delta: Int): Int = value.length + delta
