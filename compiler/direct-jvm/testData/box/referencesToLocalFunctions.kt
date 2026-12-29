// WITH_STDLIB
class Owner(val m: Int) {
    fun sum(z: Long): Long {
        fun up(y: Int): Long = y + z + m
        return listOf(1, 2).asSequence().map(::up).sum()
    }
}

fun counted(n: Int): Int {
    var count = 0
    fun visit(i: Int) {
        count += i
        if (i > 0) listOf(i - 1).asSequence().map(::visit).toList()
    }
    visit(n)
    return count
}

fun extension(n: Int): Int {
    fun String.long(y: Int) = length + y + n
    val free = String::long
    val bound = "abc"::long
    return free("a", 2) + bound(1)
}

fun javaInterface(n: Int): Int {
    var count = 0
    fun add() { count += n }
    val r = Runnable(::add)
    r.run()
    Thread(::add).run()
    return count
}

fun omitted(n: Int): List<Int> {
    fun times(x: Int, y: Int = n) = x * y
    return listOf(1, 2).asSequence().map(::times).toList()
}

fun same(n: Int): String {
    fun add(x: Int) = x + n
    return ::add.name + (::add == ::add)
}

fun box(): String {
    check(Owner(3).sum(5) == 19L)
    check(counted(4) == 10)
    check(extension(1) == 9)
    check(javaInterface(2) == 4)
    check(omitted(7) == listOf(7, 14))
    check(same(1) == "addtrue")
    return "OK"
}
