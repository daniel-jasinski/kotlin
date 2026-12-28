import sample.cast.*
import sample.client.*
import sample.dependency.*
import sample.scoped.*

fun main() {
    val ready = Packet(2)
    check(packet(ready) === ready && packet("x") == null && packet(null) == null)
    check(label(ready) == null && label("x") == "x")
    check(forcePacket(ready) === ready && assertPacket(ready) === ready && nullablePacket(null) == null)
    check(runCatching { force(null) }.exceptionOrNull() is NullPointerException)
    check(runCatching { forcePacket("x") }.exceptionOrNull() is ClassCastException)
    val key = Key("k")
    val original = Bucket(key)
    val second = original.increment()
    check(second.decrement()!!.decrement() == null)
    val a = Any()
    val b = Any()
    val entry = Entry.put<String, Any>(null, "a")
    check(entry.row!!.first == "a" && entry.row!!.last == null)
    val orphan = Entry.replace<String, Any>(null, a)
    check(orphan.row == null && orphan.old === a)
    val updated = Entry.replace(Row("b", b), a)
    check(updated.old === b && updated.row!!.last === a)
    check(matchesAny("X") && Choices.accepts("Y") && !matchesAny("data"))
    val range = Range(key, 1L shl 36)
    check(verdict(key, 0, null, false) == Verdict.Miss)
    check(verdict(key, 0, Window(null, range), false) == Verdict.Miss)
    check(verdict(key, 0, Window(key, null), true) == Verdict.Before)
    check(verdict(key, 0, Window(key, range), false) == Verdict.Before)
    check(verdict(key, 1L shl 36, Window(key, range), false) == Verdict.Accept)
    check(forward(key, 1L shl 36, Window(key, range), false) == Verdict.Accept)
    println("PASS generic calls, defaults and JVM value parameters")
}
