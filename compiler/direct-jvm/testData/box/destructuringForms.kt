// WITH_STDLIB
class Person(val name: String, var age: Int) { operator fun component1() = "first"; operator fun component2() = 2L }
class Holder(val age: Int)
val Holder.lastIndex get() = age - 1

fun box(): String {
    val p = Person("Ann", 30)
    val [a, b] = p
    [val c, var d] = p
    d++
    (val name, var age) = p
    age++
    (val years: Int = age, val lastIndex) = Holder(7)
    check(a == "first" && b == 2L && c == a && d == 3L)
    check(name == "Ann" && age == 31 && years == 7 && lastIndex == 6)
    var sum = 0
    for ([x, _] in listOf(1 to 2, 3 to 4)) sum += x
    for ((val second) in listOf(1 to 2, 3 to 4)) sum += second
    check(sum == 10)
    check(listOf(p).map { (val n = name, val age) -> n + age } == listOf("Ann30"))
    check(mapOf(1 to 2).map { [k, v] -> k + v } == listOf(3))
    return "OK"
}
