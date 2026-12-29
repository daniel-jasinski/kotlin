// K2: receiver type 'MutableList<out Number>' contains out projection which prohibits the use of 'fun <T> MutableList<T>.put(t: T): Unit'.
fun <T> MutableList<T>.put(t: T) { add(t) }
fun f(l: MutableList<out Number>, m: MutableList<*>) { l.put(1) }
