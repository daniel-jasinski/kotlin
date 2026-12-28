package sample.order

import sample.dependency.tick

fun combine(left: Int, right: Int): Int = left * 10 + right
fun effects(a: Int, b: Int): Int = combine(right = tick(b), left = tick(a))
fun nested(a: Int, b: Int, c: Int): Int = combine(right = tick(c), left = combine(right = tick(b), left = tick(a)))

fun Int.digits(first: Int, second: Int): Int = this * 100 + combine(first, second)
fun receiverEffects(a: Int, b: Int, c: Int): Int = tick(a).digits(second = tick(c), first = tick(b))
fun stableReceiver(a: Int, b: Int, c: Int): Int = a.digits(second = tick(c), first = tick(b))
fun onlyReceiver(a: Int, b: Int, c: Int): Int = tick(a).digits(second = c, first = b)
