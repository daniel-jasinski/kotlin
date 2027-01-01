// CASE: skipping
import tree.*
import androidx.compose.runtime.Composable

@Composable
fun Hello(name: String, count: Int) {
    Line("hello $name")
    if (count > 1) Line("many") else Line("few")
    for (i in 0 until count) Line("row $i")
}

@Composable
fun Main(model: Model) {
    Hello(model.name(), model.count())
    Line("constant")
    Hello("fixed", 2)
}
fun box() = recompose { Main(it) }
// CASE: defaults
import tree.*
import androidx.compose.runtime.*

@Composable fun Title(text: String = "title", size: Int = 3, tail: String = text + "!") { Line("$text $size $tail") }
@Composable fun Wide(a: Int, b: Long = 2L, c: String? = null, d: Double = 1.5, e: Boolean = true, f: Char = 'f', g: Int = a * 2, h: Int = 8, i: Int = 9, j: Int = 10, k: Int = 11, l: String = "l") { Line("$a $b $c $d $e $f $g $h $i $j $k $l") }
@Composable fun Unused(a: Int, b: Int) { Line("unused $b") }

@Composable
fun Main(model: Model) {
    val n = model.count()
    Title()
    Title(model.name())
    Title(size = n)
    Title(tail = model.name(), text = "x")
    Wide(n)
    Wide(n, l = model.name(), c = "c")
    Unused(n, 1)
}
fun box() = recompose { Main(it) }
// CASE: lambdas
import tree.*
import androidx.compose.runtime.*

@Composable fun Frame(title: String, content: @Composable () -> Unit) { Line(title); content(); Box("inner") { content() } }

@Composable
fun Main(model: Model) {
    val n = model.count()
    var clicks by remember { mutableStateOf(0) }
    Press("up") { clicks++ }
    Press("static") { log.add("pressed") }
    Press("n") { log.add("pressed $n") }
    Box("outer") {
        Line("in $clicks")
        Frame("frame") { Line("name ${model.name()}") }
        if (n > 1) Frame("more") { Line("deep $n $clicks") }
    }
    Frame("fixed") { Line("fixed content") }
}
fun box() = recompose { Main(it) }
// CASE: returns
import tree.*
import androidx.compose.runtime.*

@Composable fun Early(n: Int) {
    Line("start")
    if (n == 0) return
    Line("one")
    for (i in 1..n) { if (i == 2) continue; if (i == 4) break; Line("i $i") }
    when (n) { 1 -> return; 2 -> Line("two"); else -> { Line("else"); if (n > 2) { Line("big"); return } } }
    Line("end")
}
@Composable fun sum(n: Int): Int { val k = remember(n) { log.add("calc $n"); n * 2 }; if (n == 1) return k + 100; Line("sum $n"); return k + n }
@Composable fun label(n: Int) = if (n > 1) remember { "many" } else "few"

@Composable
fun Main(model: Model) {
    val n = model.count()
    Early(n)
    Line("sum " + sum(n))
    Line(label(n))
    val x = if (n > 2) sum(5) else if (n > 1) sum(6) + 1 else 0
    Line("x $x")
    var i = 0
    while (i < n) { Line("while ${i++}") }
    do { Line("do $i"); i -= 2 } while (i > 0)
    if (n > 1 && sum(n) > 3 || n == 0) Line("logic")
    val s: String? = if (n == 1) null else "s$n"
    Line(s?.let { label(it.length) } ?: label(0))
    listOf("a", "b").forEach { if (it == "a" && n == 2) return@forEach; Line("each $it") }
    repeat(n) { Line("repeat $it") }
}
fun box() = recompose { Main(it) }
// CASE: effects
import tree.*
import androidx.compose.runtime.*

class Plain(var v: Int)
class Steady(val v: Int)
data class Point(val x: Int, val y: String)
val LocalName = compositionLocalOf { "nobody" }

@Composable fun ShowPlain(p: Plain) { Line("plain ${p.v}") }
@Composable fun ShowSteady(p: Steady) { Line("steady ${p.v}") }
@Composable fun ShowPoint(p: Point) { Line("point $p") }
@Composable fun ShowList(l: List<String>) { Line("list $l") }
@Composable fun <T> ShowAny(t: T) { Line("any $t") }
@Composable fun String.Show(n: Int) { Line("$this $n") }
@Composable inline fun Twice(content: @Composable () -> Unit) { content(); Line("between"); content() }
class Screen(val name: String) { @Composable fun Draw(n: Int) { Line("$name $n") } }
object Fixed { @Composable fun Draw(text: String) { Line("fixed $text") } }

val kept = Plain(7)
val keptList = listOf("k")
val screen = Screen("screen")
@Composable
fun Main(model: Model) {
    val n = model.count()
    ShowPlain(kept); ShowPlain(Plain(1))
    ShowSteady(Steady(1))
    ShowPoint(Point(1, "a"))
    ShowPoint(Point(n, "b"))
    ShowList(keptList); ShowList(listOf("a"))
    ShowAny(1); ShowAny(Plain(2).v); ShowAny(Point(2, "c"))
    "ext".Show(n); model.name().Show(1)
    Twice { Line("twice $n") }
    screen.Draw(1); screen.Draw(n); Screen("new").Draw(2); Fixed.Draw("x")
    CompositionLocalProvider(LocalName provides model.name()) { Line("local " + LocalName.current) }
    SideEffect { log.add("side $n") }
    DisposableEffect(n) { log.add("enter $n"); onDispose { log.add("leave $n") } }
    LaunchedEffect(n) { log.add("launched $n") }
    val d by remember { derivedStateOf { model.count() > 1 } }
    Line("derived $d")
    key(n) { Line("keyed $n") }
}
fun box() = recompose { Main(it) }
// CASE: scopes
import tree.*
import androidx.compose.runtime.*
class Row(val id: Int) { @Composable fun Cell(t: String) { Line("$id/$t") } }
@Composable fun Rows(n: Int, content: @Composable Row.(Int) -> Unit) { for (i in 0 until n) Row(i).content(i * 2) }
@Composable fun Items(list: List<String>, item: @Composable (String, Int) -> Unit = { s, i -> Line("default $s $i") }) { list.forEachIndexed { i, s -> key(s) { item(s, i) } } }
@Composable @NonRestartableComposable fun Direct(n: Int) { Line("direct $n") }
@Composable @ReadOnlyComposable fun read(n: Int) = "read $n"
@Composable @NonSkippableComposable fun Always(n: Int) { Line("always $n") }
val greet: @Composable () -> Unit = { Line("greet") }
@Composable fun pick(f: @Composable (Int) -> String) { Line("picked " + f(3)) }
enum class Mode { A, B }
@Composable fun Modal(m: Mode, run: Runnable) { Line("$m"); run.run() }
@Composable
fun Main(model: Model) {
    val n = model.count()
    Rows(n) { Cell("c$it ${model.name()}"); if (id == 1) Line("one") }
    Items(List(n) { "item$it" })
    Items(listOf("z", "y")) { s, _ -> Line("own $s $n") }
    Direct(n); Line(read(n)); Always(1); greet()
    pick { if (it > n) "low" else remember { "high" } }
    Modal(if (n > 1) Mode.A else Mode.B, object : Runnable { override fun run() { log.add("ran $n") } })
}
fun box() = recompose { Main(it) }
// CASE: delegates
import tree.*
import androidx.compose.runtime.*
class Held { var padding by mutableFloatStateOf(0f); var name: String? by mutableStateOf(null); internal var other: String? by mutableStateOf(null, neverEqualPolicy()) }
val held = Held()
@Composable fun Main(model: Model) { val n = model.count(); held.padding = 1f; held.name = "x"; Line("${held.padding} ${held.name} $n") }
fun box() = recompose { Main(it) }
// CASE: keys
import tree.*
import androidx.compose.runtime.*
@Composable fun Held(id: String) { val n = remember { log.add("made $id"); id + "!" }; Line("held $id $n") }
@Composable fun Ten(f: @Composable (Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { f(1, 2, 3, 4, 5, 6, 7, 8, 9) }
@Composable fun Many(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int, i: Int, j: Int, k: String, l: String = "l$a") { Line("many $a$b$c$d$e$f$g$h$i$j $k $l") }
@Composable fun <T> Show(t: T, more: List<T>) { Line("show $t ${more.size}") }
@Composable fun Words(vararg w: String, tail: String = "t") { Line("words ${w.joinToString()} $tail") }
@Composable inline fun Wrap(content: @Composable () -> Unit) { Line("["); content(); Line("]") }
@Composable fun Out(n: Int) { Line("out"); Wrap { if (n == 2) return; Line("in $n"); Wrap { if (n == 3) return@Wrap; Line("deep") } }; Line("after") }
class Box(val v: Int) { override fun toString() = "Box$v" }
@Composable fun Un(b: Box, act: () -> Unit) { Line("un ${b.v}"); act() }
@Composable fun Main(model: Model) {
    val n = model.count()
    val ids = if (n % 2 == 0) listOf("a", "b", "c") else listOf("c", "a", "d", "b")
    for (i in ids) key(i) { Held("for $i") }
    ids.forEach { key(it, 1) { Held("each $it") } }
    ids.forEach { i -> if (i == "a") return@forEach; key(i) { Held("some $i") } }
    Ten { a, b, c, d, e, f, g, h, i -> Line("ten ${a + b + c + d + e + f + g + h + i} $n") }
    Many(1, 2, 3, 4, 5, 6, 7, 8, 9, n, "k")
    Many(n, 2, 3, 4, 5, 6, 7, 8, 9, 10, "k$n", "given")
    Show(1, listOf(1)); Show("s$n", ids); Show(Box(1), emptyList())
    Words("a", "b$n"); Words(*ids.toTypedArray(), tail = "x"); Words()
    Out(n)
    val b = remember { Box(7) }
    Un(b) { log.add("act $n") }
    Un(Box(8)) { log.add("act") }
    val f: () -> String = b::hashCode.let { b::toString }
    Line("ref ${f === remember { f }}")
}
fun box() = recompose { Main(it) }
// CASE: members
import tree.*
import androidx.compose.runtime.*
@JvmInline value class Dp(val v: Float)
@JvmInline value class Name(val s: String)
enum class Mode { A, B }
@Composable fun V(d: Dp, n: Name, m: Mode?, o: Int?) { Line("v ${d.v} ${n.s} $m $o") }
@Composable fun D(d: Dp = Dp(3f), n: Name = Name("x"), f: () -> Unit = {}, g: (@Composable () -> Unit)? = null) { Line("d ${d.v} ${n.s}"); f(); if (g != null) g() else Line("no g"); g?.invoke() }
interface Shape { @Composable fun Draw(n: Int) }
class Sq(val k: Int) : Shape { @Composable override fun Draw(n: Int) { Line("sq $k $n"); val x = remember(n) { log.add("calc"); n + k }; Line("x $x") } }
abstract class Base { @Composable abstract fun Go(s: String); @Composable open fun Opt() { Line("base opt") } }
object Impl : Base() { @Composable override fun Go(s: String) { Line("go $s"); Opt() } }
class Outer(val t: String) { inner class In { @Composable fun Say(n: Int) { Line("$t $n") } } }
@Composable fun State(n: Int) {
    var c by remember { mutableStateOf(0) }
    val d by remember { derivedStateOf { c * 2 } }
    Line("state $c $d $n")
    SideEffect { if (c < n) c++ }
    DisposableEffect(n) { log.add("enter $n"); onDispose { log.add("leave $n") } }
    LaunchedEffect(n) { log.add("launch $n") }
}
@Composable fun rememberThing(n: Int): String { val s = remember(n, "k") { "thing $n" }; return s }
@Composable fun Loop(n: Int) { var i = 0; while (true) { i++; if (i == 2) { Line("skip"); continue }; if (i > n) break; Line("turn $i"); key(i) { Line("keyed") } } }
@Composable fun Main(model: Model) {
    val n = model.count()
    V(Dp(n * 1f), Name("n$n"), if (n > 1) Mode.A else null, n.takeIf { it > 1 })
    D(); D(Dp(n * 1f), g = { Line("g $n") }); D(f = { log.add("f $n") })
    val s: Shape = remember { Sq(5) }; s.Draw(n); Sq(6).Draw(1)
    Impl.Go("s$n"); Outer("o").In().Say(n)
    State(n); Line(rememberThing(n)); Loop(n)
    val cs = CompositionLocalProvider(LocalN provides n) { Line("local ${LocalN.current}") }
    when { n == 1 -> Line("w1"); rememberThing(n) == "thing 2" -> Line("w2"); else -> Line("w3") }
    Line(listOf(1, 2).map { k -> remember(k) { "m$k" } }.joinToString())
}
val LocalN = compositionLocalOf { 0 }
fun box() = recompose { Main(it) }
// CASE: jumps
import tree.*
import androidx.compose.runtime.*
@Composable fun Main(model: Model) { val n = model.count(); for (i in 1..n) { if (i == 2) continue; if (i == 4) break; Line("i $i") } }
fun box() = recompose { Main(it) }
// CASE: loops
import tree.*
import androidx.compose.runtime.*
@Composable fun Main(model: Model) { val n = model.count(); var i = 0; while (i < n) { Line("while ${i++}") }; do { Line("do $i"); i -= 2 } while (i > 0) }
fun box() = recompose { Main(it) }
// CASE: branches
import tree.*
import androidx.compose.runtime.*
@Composable fun label(n: Int) = if (n > 1) remember { "many" } else "few"
@Composable fun Main(model: Model) { val n = model.count(); val s: String? = if (n == 1) null else "s$n"; Line(s?.let { label(it.length) } ?: label(0)) }
fun box() = recompose { Main(it) }
// CASE: results
import tree.*
import androidx.compose.runtime.*
@Composable fun sum(n: Int): Int { val k = remember(n) { n * 2 }; if (n == 1) return k + 100; Line("sum $n"); return k + n }
@Composable fun Main(model: Model) { val n = model.count();  val x = if (n > 2) sum(5) else if (n > 1) sum(6) + 1 else 0;  Line("x $x"); if (n > 1 && sum(n) > 3 || n == 0) Line("logic") }
fun box() = recompose { Main(it) }
// CASE: initializers
import tree.*
import androidx.compose.runtime.*
class A { val s = { 5 }; init { { 7 } } }
@Composable fun Main(model: Model) { Line("x") }
fun box() = recompose { Main(it) }
// CASE: lambda9
import tree.*
import androidx.compose.runtime.*
@Composable fun Ten(f: @Composable (Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { f(0, 1, 2, 3, 4, 5, 6, 7, 8) }
@Composable fun Main(model: Model) { val n = model.count(); Ten { a0, a1, a2, a3, a4, a5, a6, a7, a8 -> Line("ten ${a0 + a8} $n") } }
fun box() = recompose { Main(it) }
// CASE: lambda10
import tree.*
import androidx.compose.runtime.*
@Composable fun Ten(f: @Composable (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { f(0, 1, 2, 3, 4, 5, 6, 7, 8, 9) }
@Composable fun Main(model: Model) { val n = model.count(); Ten { a0, a1, a2, a3, a4, a5, a6, a7, a8, a9 -> Line("ten ${a0 + a9} $n") } }
fun box() = recompose { Main(it) }
// CASE: lambda11
import tree.*
import androidx.compose.runtime.*
@Composable fun Ten(f: @Composable (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { f(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10) }
@Composable fun Main(model: Model) { val n = model.count(); Ten { a0, a1, a2, a3, a4, a5, a6, a7, a8, a9, a10 -> Line("ten ${a0 + a10} $n") } }
fun box() = recompose { Main(it) }
// CASE: lambda19
import tree.*
import androidx.compose.runtime.*
@Composable fun Ten(f: @Composable (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { f(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18) }
@Composable fun Main(model: Model) { val n = model.count(); Ten { a0, a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18 -> Line("ten ${a0 + a18} $n") } }
fun box() = recompose { Main(it) }
// CASE: lambda20
import tree.*
import androidx.compose.runtime.*
@Composable fun Ten(f: @Composable (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { f(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19) }
@Composable fun Main(model: Model) { val n = model.count(); Ten { a0, a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19 -> Line("ten ${a0 + a19} $n") } }
fun box() = recompose { Main(it) }
// CASE: receiver9
import tree.*
import androidx.compose.runtime.*
@Composable fun Ten(f: @Composable String.(Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit) { "r".f(0, 1, 2, 3, 4, 5, 6, 7, 8) }
@Composable fun Main(model: Model) { val n = model.count(); Ten { a0, a1, a2, a3, a4, a5, a6, a7, a8 -> Line("ten ${a0 + a8} $n $this") } }
fun box() = recompose { Main(it) }
// CASE: function10
import tree.*
import androidx.compose.runtime.*
@Composable fun Many(a0: Int, a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int) { Line("many ${a0 + a9}") }
class C { @Composable fun Many(a0: Int, a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int) { Line("cmany ${a0 + a9}") } }
@Composable fun Main(model: Model) { val n = model.count(); Many(0, 1, 2, 3, 4, 5, 6, 7, 8, 9); Many(n, n, n, n, n, n, n, n, n, n); C().Many(0, 1, 2, 3, 4, 5, 6, 7, 8, 9) }
fun box() = recompose { Main(it) }
// CASE: function11
import tree.*
import androidx.compose.runtime.*
@Composable fun Many(a0: Int, a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int, a10: Int) { Line("many ${a0 + a10}") }
class C { @Composable fun Many(a0: Int, a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int, a10: Int) { Line("cmany ${a0 + a10}") } }
@Composable fun Main(model: Model) { val n = model.count(); Many(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10); Many(n, n, n, n, n, n, n, n, n, n, n); C().Many(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10) }
fun box() = recompose { Main(it) }
// CASE: function21
import tree.*
import androidx.compose.runtime.*
@Composable fun Many(a0: Int, a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int, a10: Int, a11: Int, a12: Int, a13: Int, a14: Int, a15: Int, a16: Int, a17: Int, a18: Int, a19: Int, a20: Int) { Line("many ${a0 + a20}") }
class C { @Composable fun Many(a0: Int, a1: Int, a2: Int, a3: Int, a4: Int, a5: Int, a6: Int, a7: Int, a8: Int, a9: Int, a10: Int, a11: Int, a12: Int, a13: Int, a14: Int, a15: Int, a16: Int, a17: Int, a18: Int, a19: Int, a20: Int) { Line("cmany ${a0 + a20}") } }
@Composable fun Main(model: Model) { val n = model.count(); Many(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20); Many(n, n, n, n, n, n, n, n, n, n, n, n, n, n, n, n, n, n, n, n, n); C().Many(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20) }
fun box() = recompose { Main(it) }
