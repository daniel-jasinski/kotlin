// K2: unresolved reference 'length' on receiver of type 'Nothing'.
fun <R : CharSequence> mn(x: () -> R?): List<R> = TODO()
fun f(n: Nothing?) { for (x in mn { null.also { } }) x.length }
