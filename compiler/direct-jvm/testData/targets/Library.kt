package library

var cell = 0

fun plain() = cell

inline fun twice(action: () -> Unit) { action(); action() }

fun twice(number: Int) = 2 * number

inline val <T> List<T>.head: T get() = this[0]

var direct: Int
    get() = cell
    inline set(value) { cell = value }
