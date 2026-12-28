package sample.order

fun pick(first: Long, second: Long): Long = first
fun pickInt(first: Int, second: Int): Int = first
fun longIdentity(value: Long): Long = value
fun intIdentity(value: Int): Int = value

fun reversed(a: Long, b: Long): Long = pick(second = longIdentity(b), first = longIdentity(a))
fun reversedInt(a: Int, b: Int): Int = pickInt(second = intIdentity(b), first = intIdentity(a))
fun reads(a: Long, b: Long): Long = pick(second = b, first = a)
fun mixed(a: Long, b: Long): Long = pick(second = longIdentity(b), first = a)
fun local(a: Long, b: Long): Long {
    val result = reversed(a, b)
    return result
}
fun third(first: Long, second: Long, third: Long): Long = third
fun three(a: Long, b: Long, c: Long) = third(third = longIdentity(c), first = longIdentity(a), second = longIdentity(b))
fun swap(a: Long, b: Long) = pick(second = b, first = longIdentity(a))
fun reverseThree(a: Long, b: Long, c: Long) = third(third = longIdentity(c), second = longIdentity(b), first = longIdentity(a))
