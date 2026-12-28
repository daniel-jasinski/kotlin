package sample.order

import sample.dependency.tick

fun combine(left: Int, right: Int): Int = left * 10 + right
fun effects(a: Int, b: Int): Int = combine(right = tick(b), left = tick(a))
fun nested(a: Int, b: Int, c: Int): Int = combine(right = tick(c), left = combine(right = tick(b), left = tick(a)))
