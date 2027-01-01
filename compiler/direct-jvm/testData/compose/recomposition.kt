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
// CASE: annotated
import tree.*
import androidx.compose.runtime.*

@Composable fun Take(f: @Composable () -> Unit) { Line("take"); f() }
@Composable fun <T> Any2(f: T): T { Line("any"); return f }
val top = @Composable { Line("top") }
val topArg = @Composable { n: Int -> Line("topArg $n"); n * 2 }
fun make(n: Int) = @Composable { s: String -> Line("made $n $s") }
@Composable fun Main(model: Model) {
    val n = model.count()
    val own = @Composable { Line("own $n") }
    own(); top(); Line("r ${topArg(n)}"); make(n)("x")
    Take @Composable { Line("arg $n") }
    Take(@Composable { Line("arg2") })
    Take(f = @Composable { Line("named $n") })
    Any2(@Composable { Line("generic $n") })()
    val list = listOf(@Composable { Line("one") }, @Composable { Line("two $n") })
    for (l in list) l()
    val m: Map<String, @Composable () -> Unit> = mapOf("a" to @Composable { Line("mapped $n") })
    m.getValue("a")()
    val maybe = if (n > 1) (@Composable { Line("big") }) else null
    maybe?.invoke()
    val w = when { n > 1 -> (@Composable { Line("w1") }); else -> (@Composable { Line("w2") }) }
    w()
}
fun box() = recompose { Main(it) }
// CASE: properties
import tree.*
import androidx.compose.runtime.*

val LocalSize = compositionLocalOf { 1 }
val size: Int @Composable get() = LocalSize.current * 2
val only: Int @Composable @ReadOnlyComposable get() = LocalSize.current * 3
val String.twice: String @Composable get() { val s = remember(this) { log.add("twice $this"); this + this }; Line("in $s"); return s }
val unit: Unit @Composable get() { Line("unit") }
private val hidden: Int @Composable get() = remember { 7 }
interface Colors { val main: String @Composable get; val more: String @Composable get() = "more " + main }
class Red(val k: Int) : Colors { override val main: String @Composable get() { Line("red $k"); return "red$k" } }
open class Open { open val v: Int @Composable get() = 1 }
class Under : Open() { override val v: Int @Composable get() = super.v + size }
object Theme { val colors: Colors @Composable get() = remember { Red(3) }; @get:Composable val site: Int get() = hidden }
class Gen<T>(val t: T) { val <U> U.both: String @Composable get() = "$t $this"; @Composable fun go() = 5.both; val nul: T? @Composable get() = t.takeIf { size > 2 } }
@Composable fun Main(model: Model) {
    val n = model.count()
    CompositionLocalProvider(LocalSize provides n) { Line("$size $only"); unit; Line(Theme.colors.more) }
    Line("s$n".twice); Line("${Under().v} ${Theme.site} ${Gen("g").go()} ${Gen(n).nul}")
    val f = { "no" }
    if (n > 1) Line("${size + only}") else unit
}
fun box() = recompose { Main(it) }
// CASE: references
import tree.*
import androidx.compose.runtime.*

@Composable fun Foo() { Line("foo") }
@Composable fun Text(s: String) { Line("text $s") }
@Composable fun TextD(s: String, n: Int = 5, t: String = s + n) { Line("textd $s $n $t") }
@Composable fun Num(n: Int): Int { Line("num $n"); return n + 1 }
@Composable fun Bare(n: Int): Int = remember { n * 2 }
@Composable inline fun Inl(s: String) { Line("inl $s") }
@Composable @NonRestartableComposable fun Free(s: String) { Line("free $s") }
@Composable fun <T> Gen(t: T) { Line("gen $t") }
@Composable fun Many(vararg s: String) { Line("many ${s.size}") }
@Composable fun String.Ext(n: Int) { Line("ext $this $n") }
class K(val k: Int) { @Composable fun Draw(n: Int) { Line("draw $k $n") }; @Composable fun Go(): Int = k; @Composable fun Zip() { Line("zip $k") }; val self2: @Composable () -> Unit = this::Zip; override fun toString() = "K" }
@Composable fun One(f: @Composable (String) -> Unit) { Line("one"); f("a"); val t: @Composable (String) -> Unit = ::Text; if (f == t) Line("same") else Line("other") }
@Composable fun Zero(f: @Composable () -> Unit) { f() }
@Composable fun Ask(f: @Composable (Int) -> Int) { Line("ask ${f(3)}") }
@Composable inline fun Inside(f: @Composable (String) -> Unit) { Line("<"); f("i"); Line(">") }
@Composable fun Two(f: @Composable (String, Int) -> Unit) { f("two", 2) }
@Composable fun OnK(k: K, f: @Composable (K, Int) -> Unit) { f(k, 9) }
val top: @Composable (String) -> Unit = ::Text
@Composable fun Main(model: Model) {
    val n = model.count()
    One(::Text); One(::TextD); One(::Free); One(::Gen); One(::Inl); One(top)
    Zero(::Foo); Ask(::Num); Ask(::Bare); Two(::TextD); Two(String::Ext)
    Inside(::Text); Inside(::Free); Inside(::TextD)
    val k = remember { K(1) }
    OnK(k, K::Draw); k.self2()
    @Composable fun Local(s: String) { Line("local $s $n") }
    One(::Local)
    val pick: @Composable (String) -> Unit = if (n > 1) ::Text else ::Free
    pick("picked")
    Zero(k::Zip)
    OneV(n, ::Text); OneV(n, ::TextD); OneV(n, ::Free); OneV(n, ::Gen); OneV(n, ::Local); OneV(n, top); OnV(k, n, K::Draw); OnV(K(n), n, K::Draw); TwoV(n, String::Ext); TwoV(n, ::TextD); AskV(n, ::Num); AskV(n, ::Bare); AskT(n, ::Num)
    when (n) { 1 -> top("t$n"); else -> pick("q$n") }
}
@Composable fun String.Say(s: String) { Line("say $this $s") }
@Composable fun Ask2(f: @Composable (Int) -> Unit) { f(4) }
@Composable fun OneV(n: Int, f: @Composable (String) -> Unit) { f("v$n"); f("const") }
@Composable fun OnV(k: K, n: Int, f: @Composable (K, Int) -> Unit) { f(k, n); f(K(n), 5) }
@Composable fun TwoV(n: Int, f: @Composable (String, Int) -> Unit) { f("two", n); f("v$n", 2) }
@Composable fun AskV(n: Int, f: @Composable (Int) -> Int) { Line("askv ${f(n)}") }
@Composable fun <T> AskT(n: T, f: @Composable (T) -> T) { Line("askt ${f(n)}") }
fun box() = recompose { Main(it) }
// CASE: interfaces
import tree.*
import androidx.compose.runtime.*

fun interface Sam { @Composable fun Go() }
fun interface Pres<T> { @Composable fun Show(t: T, n: Int): String }
fun interface Ctx { @Composable fun String.Say(n: Int) }
fun interface Deep : Sam { fun plain() = 5 }
val top = Sam { Line("top") }
fun make(n: Int) = Sam { Line("made $n"); val k = remember { log.add("rem"); n * 2 }; Line("k $k") }
@Composable fun Use(s: Sam) { Line("use"); s.Go() }
@Composable fun <T> UseP(t: T, p: Pres<T>) { Line("usep " + p.Show(t, 3)) }
@Composable fun UseC(c: Ctx) { with(c) { "x".Say(2) } }
class Impl(val n: Int) : Sam { @Composable override fun Go() { Line("impl $n") } }
@Composable fun Foo() { Line("foo") }
val fn: @Composable () -> Unit = { Line("fn") }
@Composable fun State(s: MutableState<Int>) { val x = Sam { Line("in ${s.value}") }; Line("state"); x.Go(); Press("inc") { s.value++ } }
inline fun <reified T : Any> makeR(): Sam = Sam { Line(T::class.simpleName!!) }
inline fun makeD(crossinline text: () -> String): Sam = Sam { Line(text()) }
@Composable fun Main(model: Model) {
    val n = model.count()
    Use { Line("lam $n") }; Use(Sam { Line("ctor") }); Use(top); Use(Impl(n)); Use(make(n)); Use(::Foo); Use(Sam(fn)); Use(fn)
    UseP("a") { t, k -> Line("p $t $k"); "r$n" }; UseP(n) { t, k -> remember(t) { "q$t$k" } }
    UseC { Line("$this $it $n") }
    val d = Deep { Line("deep") }; Use(d); Line("${d.plain()}")
    val s: Sam = object : Sam { @Composable override fun Go() { Line("object $n") } }; Use(s)
    State(remember { mutableStateOf(0) })
    makeR<String>().Go(); makeD { "decorated $n" }.Go()
}
fun box() = recompose { Main(it) }
// CASE: overridable
import tree.*
import androidx.compose.runtime.*

interface Face { @Composable fun Draw(a: String = "da", b: Int = a.length) ; @Composable fun Calc(n: Int = 4): Int; @Composable fun Body(content: @Composable () -> Unit = { Inner() }); @Composable fun Inner() { Line("inner") } }
abstract class Abs(val k: Int) { @Composable abstract fun Part(x: Int = k, y: String = remember { log.add("part"); "r$k" }) }
open class Base(private val p: Int) { @Composable open fun Show(t: String = "base$p", f: () -> Int = { p + 1 }) { Line("$t ${f()} $p") }
  @Composable open fun Num(x: Int = p): Int = x * 2
  @Composable protected open fun Hidden(x: Int = 7) { Line("hidden $x") }
  @Composable fun CallHidden(n: Int) { Hidden(); Hidden(n) } }
class F1(val s: String) : Face { @Composable override fun Draw(a: String, b: Int) { Line("$s $a $b") }; @Composable override fun Calc(n: Int): Int = remember(n) { n * 10 }; @Composable override fun Body(content: @Composable () -> Unit) { Line("body"); content() } }
class A1(k: Int) : Abs(k) { @Composable override fun Part(x: Int, y: String) { Line("part $x $y $k") } }
class B1(p: Int) : Base(p) { @Composable override fun Show(t: String, f: () -> Int) { super.Show("sub $t", f); Line("b1") }; @Composable override fun Num(x: Int): Int = super.Num(x) + 1 }
abstract class Gen<T>(val t: T) { @Composable abstract fun G(x: T = t, n: Int = 2): T }
class G1 : Gen<String>("gt") { @Composable override fun G(x: String, n: Int): String { Line("g $x $n"); return x + n } }
@Composable fun Use(f: Face, n: Int) { f.Draw(); f.Draw("x$n"); f.Draw(b = n); f.Draw("c", 3); Line("calc ${f.Calc()} ${f.Calc(n)}"); f.Body(); f.Body { Line("own $n") } }
@Composable fun Main(model: Model) {
    val n = model.count()
    Use(F1("f"), n); Use(remember { F1("g") }, n)
    val a: Abs = A1(n); a.Part(); a.Part(3); a.Part(y = "yy")
    val b = Base(n); b.Show(); b.Show("t$n"); b.Show { 99 }; Line("${b.Num()} ${b.Num(n)}"); b.CallHidden(n)
    val c: Base = B1(n); c.Show(); c.Show("t"); Line("${c.Num()}"); B1(3).Show()
    val g: Gen<String> = G1(); Line(g.G()); Line(G1().G(n = n))
}
fun box() = recompose { Main(it) }
// CASE: crossinline
import tree.*
import androidx.compose.runtime.*

class Rows { val all = ArrayList<@Composable (Int) -> Unit>(); val n = ArrayList<Int>(); fun items(count: Int, f: @Composable (Int) -> Unit) { all.add(f); n.add(count) }; fun item(f: @Composable () -> Unit) { all.add { f() }; n.add(1) } }
inline fun <T> Rows.each(list: List<T>, crossinline key: (T) -> Any = { 0 }, crossinline content: @Composable Rows.(T) -> Unit) { items(list.size) { key(list[it]); content(list[it]) } }
inline fun <T> Rows.eachIndexed(list: List<T>, crossinline content: @Composable (Int, T) -> Unit) = items(list.size) { content(it, list[it]) }
inline fun hold(crossinline f: @Composable () -> Unit): @Composable () -> Unit = { Line("held"); f(); f() }
inline fun holdN(crossinline f: @Composable (Int) -> Int): @Composable () -> Unit = { Line("n ${f(1)} ${f(2)}") }
inline fun deep(crossinline f: @Composable () -> Unit) = hold { Line("deep"); f() }
inline fun two(crossinline a: @Composable () -> Unit, crossinline b: @Composable (String) -> Unit): @Composable () -> Unit = { a(); b("x"); a() }
@Composable fun Lazy(build: Rows.() -> Unit) { val r = Rows(); r.build(); for (i in r.all.indices) for (k in 0 until r.n[i]) key(i, k) { r.all[i](k) } }
class Cell(content: @Composable () -> Unit = { }) { @PublishedApi internal var content by mutableStateOf(content); inline fun show(crossinline c: @Composable () -> Unit) { this.content = { c() } }; @Composable fun Place() { content() } }
@Composable fun Main(model: Model) {
    val n = model.count(); val list = List(n) { "e$it" }
    Lazy { each(list) { Line("row $it $n"); if (it == "e1") Line("one") }; each(list, { it.length }) { s -> val k = remember { s + "r" }; Line(k); Line("z") }
        item { Line("single $n") }; eachIndexed(list) { i, s -> if (i == 0) return@eachIndexed; Line("$i $s") } }
    hold { Line("a $n") }(); hold { val x = remember(n) { "q$n" }; Line(x) }(); holdN { if (it == 2) return@holdN 7; remember(n) { it + n } }(); deep { Line("d $n") }()
    two({ Line("t1") }, { Line("$it $n") })()
    val c = remember { Cell() }; if (n > 1) c.show { val s = remember { "string" }; Line("$s $n") } else c.show { val i = remember { 1 }; Line("$i") }; c.Place()
}
fun box() = recompose { Main(it) }
// CASE: crossinlineLibrary
// MODULE: library
// FILE: library.kt
import tree.*
import androidx.compose.runtime.*

class Rows { val all = ArrayList<@Composable (Int) -> Unit>(); val n = ArrayList<Int>(); fun items(count: Int, f: @Composable (Int) -> Unit) { all.add(f); n.add(count) }; fun item(f: @Composable () -> Unit) { all.add { f() }; n.add(1) } }
inline fun <T> Rows.each(list: List<T>, crossinline key: (T) -> Any = { 0 }, crossinline content: @Composable Rows.(T) -> Unit) { items(list.size) { key(list[it]); content(list[it]) } }
inline fun <T> Rows.eachIndexed(list: List<T>, crossinline content: @Composable (Int, T) -> Unit) = items(list.size) { content(it, list[it]) }
inline fun hold(crossinline f: @Composable () -> Unit): @Composable () -> Unit = { Line("held"); f(); f() }
inline fun holdN(crossinline f: @Composable (Int) -> Int): @Composable () -> Unit = { Line("n ${f(1)} ${f(2)}") }
inline fun deep(crossinline f: @Composable () -> Unit) = hold { Line("deep"); f() }
inline fun two(crossinline a: @Composable () -> Unit, crossinline b: @Composable (String) -> Unit): @Composable () -> Unit = { a(); b("x"); a() }
class Cell(content: @Composable () -> Unit = { }) { @PublishedApi internal var content by mutableStateOf(content); inline fun show(crossinline c: @Composable () -> Unit) { this.content = { c() } }; @Composable fun Place() { content() } }
// MODULE: main(library)
// FILE: main.kt
import tree.*
import androidx.compose.runtime.*

@Composable fun Lazy(build: Rows.() -> Unit) { val r = Rows(); r.build(); for (i in r.all.indices) for (k in 0 until r.n[i]) key(i, k) { r.all[i](k) } }
@Composable fun Main(model: Model) {
    val n = model.count(); val list = List(n) { "e$it" }
    Lazy { each(list) { Line("row $it $n"); if (it == "e1") Line("one") }; each(list, { it.length }) { s -> val k = remember { s + "r" }; Line(k); Line("z") }
        item { Line("single $n") }; eachIndexed(list) { i, s -> if (i == 0) return@eachIndexed; Line("$i $s") } }
    hold { Line("a $n") }(); hold { val x = remember(n) { "q$n" }; Line(x) }(); holdN { if (it == 2) return@holdN 7; remember(n) { it + n } }(); deep { Line("d $n") }()
    two({ Line("t1") }, { Line("$it $n") })()
    val c = remember { Cell() }; if (n > 1) c.show { val s = remember { "string" }; Line("$s $n") } else c.show { val i = remember { 1 }; Line("$i") }; c.Place()
}
fun box() = recompose { Main(it) }
// CASE: overridableLibrary
// MODULE: library
// FILE: library.kt
import tree.*
import androidx.compose.runtime.*

interface Face { @Composable fun Draw(a: String = "da", b: Int = a.length) ; @Composable fun Calc(n: Int = 4): Int; @Composable fun Body(content: @Composable () -> Unit = { Inner() }); @Composable fun Inner() { Line("inner") } }
abstract class Abs(val k: Int) { @Composable abstract fun Part(x: Int = k, y: String = remember { log.add("part"); "r$k" }) }
open class Base(private val p: Int) { @Composable open fun Show(t: String = "base$p", f: () -> Int = { p + 1 }) { Line("$t ${f()} $p") }
  @Composable open fun Num(x: Int = p): Int = x * 2
  @Composable protected open fun Hidden(x: Int = 7) { Line("hidden $x") }
  @Composable fun CallHidden(n: Int) { Hidden(); Hidden(n) } }
class F1(val s: String) : Face { @Composable override fun Draw(a: String, b: Int) { Line("$s $a $b") }; @Composable override fun Calc(n: Int): Int = remember(n) { n * 10 }; @Composable override fun Body(content: @Composable () -> Unit) { Line("body"); content() } }
class A1(k: Int) : Abs(k) { @Composable override fun Part(x: Int, y: String) { Line("part $x $y $k") } }
class B1(p: Int) : Base(p) { @Composable override fun Show(t: String, f: () -> Int) { super.Show("sub $t", f); Line("b1") }; @Composable override fun Num(x: Int): Int = super.Num(x) + 1 }
abstract class Gen<T>(val t: T) { @Composable abstract fun G(x: T = t, n: Int = 2): T }
class G1 : Gen<String>("gt") { @Composable override fun G(x: String, n: Int): String { Line("g $x $n"); return x + n } }

@JvmInline value class Px(val v: Int) { @Composable fun add(n: Int = 2): Px = Px(v + n) }
interface More { @Composable fun Pad(p: Px = Px(3), q: Int = 1); @Composable fun String.Ext(a: Int = 5); @Composable fun Many(a: Int = 1, b: Int = 2, c: Int = 3, d: Int = 4, e: Int = 5, f: Int = 6, g: Int = 7, h: Int = 8, i: Int = 9, j: Int = 10, k: Int = a + j); @Composable fun With(a: String = "w") { Line("with $a") }; @Composable fun W2(p: Px = Px(8)) { Line("w2 $p") } }
open class More1(val z: Int) : More { @Composable override fun Pad(p: Px, q: Int) { Line("pad $p $q $z") }; @Composable override fun String.Ext(a: Int) { Line("ext $this $a $z") }; @Composable override fun Many(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int, i: Int, j: Int, k: Int) { Line("many $a $b $c $d $e $f $g $h $i $j $k") }
  @Composable open fun String.OpenExt(a: String = this + z, p: Px = Px(z)) { Line("openext $this $a $p") } }
@Composable fun free(a: Int = 3, f: @Composable (Int) -> Unit = { Line("free $it") }) { f(a) }
val Px.wide: Px @Composable get() = Px(v * 2)
@Composable fun Px.half(): Px = Px(v / 2)
open class Names { @Composable open fun calc(p: Px): Px = Px(p.v + 1); open val Px.twice: Px @Composable get() = Px(v * 4); @Composable fun fin(p: Px = Px(6)): Px = p }
internal val hid: Int @Composable get() = 5
@Composable fun seen(): Int = hid
// MODULE: main(library)
// FILE: main.kt
import tree.*
import androidx.compose.runtime.*

@Composable fun Use(f: Face, n: Int) { f.Draw(); f.Draw("x$n"); f.Draw(b = n); f.Draw("c", 3); Line("calc ${f.Calc()} ${f.Calc(n)}"); f.Body(); f.Body { Line("own $n") } }
@Composable fun more(m: More, n: Int) { m.Pad(); m.Pad(Px(n)); m.Pad(q = n); with(m) { "s".Ext(); "t$n".Ext(n) }; m.Many(); m.Many(c = n, k = 9); m.With(); m.With("$n"); m.W2(); m.W2(Px(n)) }
class Sub(p: Int) : Base(p) { @Composable override fun Hidden(x: Int) { Line("sub hidden $x") }; @Composable fun Call(n: Int) { Hidden(); Hidden(n) } }
class Sub2 : More { @Composable override fun Pad(p: Px, q: Int) { Line("pad2 $p $q") }; @Composable override fun String.Ext(a: Int) { Line("ext2 $this $a") }; @Composable override fun Many(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int, i: Int, j: Int, k: Int) { Line("many2 $a $k") }; @Composable override fun With(a: String) { Line("with2 $a") } }
class Names2 : Names() { @Composable override fun calc(p: Px): Px = Px(super.calc(p).v * 10); override val Px.twice: Px @Composable get() = Px(v * 5) }
@Composable fun names(k: Names, n: Int) { Line("${Px(n).add()} ${Px(n).add(n)} ${seen()} ${k.calc(Px(n))} ${k.fin()} ${k.fin(Px(n))} ${Px(n).wide} ${Px(n).half()} ${with(k) { Px(n).twice }}") }
@Composable fun Main(model: Model) {
    val n = model.count()
    names(Names(), n); names(Names2(), n)
    more(More1(n), n); more(Sub2(), n); with(More1(n)) { "o".OpenExt(); "o".OpenExt("z$n") }; Sub(n).Call(n); free(); free(n); free { Line("mine $it $n") }
    names(Names(), n); names(Names2(), n)
    Use(F1("f"), n); Use(remember { F1("g") }, n)
    val a: Abs = A1(n); a.Part(); a.Part(3); a.Part(y = "yy")
    val b = Base(n); b.Show(); b.Show("t$n"); b.Show { 99 }; Line("${b.Num()} ${b.Num(n)}"); b.CallHidden(n)
    val c: Base = B1(n); c.Show(); c.Show("t"); Line("${c.Num()}"); B1(3).Show()
    val g: Gen<String> = G1(); Line(g.G()); Line(G1().G(n = n))
}
fun box() = recompose { Main(it) }
// CASE: inlined
import tree.*
import androidx.compose.runtime.*
@Composable inline fun Col(gap: Int = 1, name: String = "col", content: @Composable Wide.() -> Unit) { Line("$name $gap"); ComposeNode<Node, Ap>({ Node("c") }, { set(name) { text = it } }, { Wide.content() }) }
object Wide { @Composable fun inside(s: String) { Line("inside $s") } }
typealias Ap = Applier<Node>
@Composable inline fun Plain(content: @Composable () -> Unit) { Line("p1"); content(); Line("p2") }
@Composable inline fun Arg(n: Int, crossinline c: @Composable (Int) -> Unit, tail: @Composable () -> Unit = { Line("tail") }) { c(n); Hold { c(n + 1) }; tail() }
@Composable fun Hold(f: @Composable () -> Unit) { Line("hold"); f() }
@Composable inline fun <reified T> Kind(t: T, show: @Composable (T) -> String): String { val r = remember(t) { T::class.simpleName + t }; return show(t) + r }
@Composable inline fun calc(n: Int = 5, f: (Int) -> Int = { it * 2 }): Int = f(n)
@Composable @NonRestartableComposable inline fun Two(a: @Composable () -> Unit, b: @Composable () -> Unit, flag: Boolean = true) { if (flag) a() else b(); b() }
@Composable inline fun Bare(n: Int = 3) { Line("bare $n") }
@Composable fun Early(n: Int) { Col { if (n == 1) return; Line("early $n") }; Line("after early") }
@Composable fun Ret(n: Int): Int { Plain { if (n > 1) return n * 7 }; return 1 }
@Composable fun Main(model: Model) {
    val n = model.count(); var s by remember { mutableStateOf(0) }
    Col { Line("in $n"); inside("x$s"); Press("inc") { s++ } }
    Col(n, "two") { val k = remember { n }; Line("k $k"); Plain { Line("nested $n"); if (n > 1) Line("big") } }
    Col(name = "only") { if (n == 1) return@Col; Line("rest") }
    Plain { Plain { Plain { Line("deep $s") } } }
    Arg(n, { Line("arg $it $s") }); Arg(n, { val q = remember { it }; Line("argq $it $q") }) { Line("own tail $n") }
    Line(Kind("v$n") { it + "!" }); Line(Kind(n) { remember(it) { "r$it" } }); Line("${calc()} ${calc(n)} ${calc(n) { it + n }} ${calc { it - n }}")
    Two({ Line("a $n") }, { Line("b") }); Two({ Line("a2") }, { Line("b2 $n") }, n > 1)
    Bare(); Bare(n); Early(n); Line("ret ${Ret(n)}"); Plain(::Foo); Col { Foo() }
    for (i in 0 until n) Col(i) { Line("loop $i") }
    val f: @Composable () -> Unit = { Plain { Line("lam $n") } }; f(); Plain(f)
}
@Composable fun Foo() { Line("foo") }
fun box() = recompose { Main(it) }
// CASE: once
import tree.*
import androidx.compose.runtime.*
class Build { val all = ArrayList<@Composable () -> Unit>(); fun item(f: @Composable () -> Unit) { all.add(f) } }
val first: @Composable () -> Unit = { Line("first"); second() }
val second: @Composable () -> Unit = { Line("second") }
@Composable fun Lazy(b: Build.() -> Unit) { val x = Build(); x.b(); for (i in x.all) Show(i) }
@Composable fun Show(f: @Composable () -> Unit) { Line("show"); f() }
interface Skin { val body: @Composable () -> Unit get() = { Line("skin") }; fun more(): @Composable (Int) -> Unit = { Line("more $it") } }
object Dark : Skin { val own: @Composable () -> Unit = { Line("dark"); Show { Line("in dark") } }; private val hid = 7; fun f(): @Composable () -> Unit = { Line("hid $hid") } }
enum class Kinds(val f: @Composable () -> Unit) { A({ Line("kind a") }), B({ Line("kind b") }); @Composable fun Go() { f(); Show { Line("go") } } }
inline fun keep(f: () -> Unit) { f() }
inline fun make(crossinline f: () -> String): () -> @Composable () -> Unit = { val s = f(); { Line("made") } }
@Composable fun Main(model: Model) {
    val n = model.count()
    Lazy { item { Line("one") }; item { Line("two $n") }; item { Show { Line("three") } }; keep { item { Line("kept") } } }
    Show { Line("plain") }; Show { Show { Show { Line("deep") } } }
    Show(first); Show(Dark.body); Dark.more()(3); Show(Dark.own); Show(Dark.f()); Kinds.entries.forEach { it.Go() }
    val o = object { val g: @Composable () -> Unit = { Line("object") }; fun h() = g }; Show(o.h())
    fun local(): @Composable () -> Unit = { Line("local") }
    Show(local()); Show(make { "x" }())
    val same = remember { ArrayList<Any>() }; val l: @Composable () -> Unit = { Line("same") }; same.add(l); Show(l); Line("${same.all { it === l }}")
    Lazy { for (i in 0 until n) item { Line("loop") } }
}
fun box() = recompose { Main(it) }
// CASE: inlinedLibrary
// MODULE: library
// FILE: library.kt
import tree.*
import androidx.compose.runtime.*
@Composable inline fun Col(gap: Int = 1, name: String = "col", content: @Composable Wide.() -> Unit) { Line("$name $gap"); ComposeNode<Node, Ap>({ Node("c") }, { set(name) { text = it } }, { Wide.content() }) }
object Wide { @Composable fun inside(s: String) { Line("inside $s") } }
typealias Ap = Applier<Node>
@Composable inline fun Plain(content: @Composable () -> Unit) { Line("p1"); content(); Line("p2") }
@Composable inline fun Arg(n: Int, crossinline c: @Composable (Int) -> Unit, tail: @Composable () -> Unit = { Line("tail") }) { c(n); Hold { c(n + 1) }; tail() }
@Composable fun Hold(f: @Composable () -> Unit) { Line("hold"); f() }
@Composable inline fun <reified T> Kind(t: T, show: @Composable (T) -> String): String { val r = remember(t) { T::class.simpleName + t }; return show(t) + r }
@Composable inline fun calc(n: Int = 5, f: (Int) -> Int = { it * 2 }): Int = f(n)
@Composable @NonRestartableComposable inline fun Two(a: @Composable () -> Unit, b: @Composable () -> Unit, flag: Boolean = true) { if (flag) a() else b(); b() }
@Composable inline fun Bare(n: Int = 3) { Line("bare $n") }
// MODULE: main(library)
// FILE: main.kt
import tree.*
import androidx.compose.runtime.*
@Composable fun Early(n: Int) { Col { if (n == 1) return; Line("early $n") }; Line("after early") }
@Composable fun Ret(n: Int): Int { Plain { if (n > 1) return n * 7 }; return 1 }
@Composable fun Main(model: Model) {
    val n = model.count(); var s by remember { mutableStateOf(0) }
    Col { Line("in $n"); inside("x$s"); Press("inc") { s++ } }
    Col(n, "two") { val k = remember { n }; Line("k $k"); Plain { Line("nested $n"); if (n > 1) Line("big") } }
    Col(name = "only") { if (n == 1) return@Col; Line("rest") }
    Plain { Plain { Plain { Line("deep $s") } } }
    Arg(n, { Line("arg $it $s") }); Arg(n, { val q = remember { it }; Line("argq $it $q") }) { Line("own tail $n") }
    Line(Kind("v$n") { it + "!" }); Line(Kind(n) { remember(it) { "r$it" } }); Line("${calc()} ${calc(n)} ${calc(n) { it + n }} ${calc { it - n }}")
    Two({ Line("a $n") }, { Line("b") }); Two({ Line("a2") }, { Line("b2 $n") }, n > 1)
    Bare(); Bare(n); Early(n); Line("ret ${Ret(n)}"); Plain(::Foo); Col { Foo() }
    for (i in 0 until n) Col(i) { Line("loop $i") }
    val f: @Composable () -> Unit = { Plain { Line("lam $n") } }; f(); Plain(f)
}
@Composable fun Foo() { Line("foo") }
fun box() = recompose { Main(it) }
// CASE: interfacesMadeEachTime
import tree.*
import androidx.compose.runtime.*
fun interface Sam { @Composable fun Draw(n: Int) }
@Composable fun Sams(n: String, s: Sam) { log.add("Sams $n"); s.Draw(1) }
@Composable fun Main(model: Model) {
    val m0 = model.count(); val m1 = model.name(); val m2 = model.flag.value; val y = 5; val u = listOf(m0)
    Sams("none") { }
    Sams("int") { log.add("$m0") }
    Sams("const") { log.add("$y") }
    if (!m2) Sams("if") { log.add("$m1") }
    when { m2 -> {}; else -> { Sams("when") { g -> log.add("$m1 $g") } } }
    when { m2 -> {}; else -> { Sams("when2") { g -> for (i in 0..1) { log.add("$m1 $i") } } } }
    Sams("for") { g -> for (i in 0..1) { Line("$m1 $i") } }
    Sams("also") { g -> m0.also { i -> Line("$m1 $i") } }
    Sams("line") { g -> Line("$m1") }
    Sams("list") { g -> Line("$u") }
    Sams("rem") { g -> Line("$m1 ${remember { m1 }}") }
    Sams("for2") { g -> for (i in 0 until (m0 and 3)) { Line("$m1 $i") } }
    Sams("g") { g -> Line("$g") }
    Sams("f2") { log.add("$m0 $m1") }
    Sams("remo") { remember { log.add("x") } }
}
fun box() = recompose { Main(it) }
// CASE: keysThatNeverChange
import tree.*
import androidx.compose.runtime.*

fun said(s: String): String { log.add("said $s"); return s }
@Composable inline fun twice(n: Int, f: @Composable (Int) -> Unit) { var k by remember { mutableStateOf(n) }; f(k); Press("more $n") { k++ } }
class Screen(val n: Int) { @Composable fun Show() { twice(n) { Line("show $it") }; val late by lazy { said("late $n") }; Line(late) } }
@Composable fun Main(model: Model) {
    val n = model.count()
    Line(remember(remember { said("once") }, n) { "a$n" })
    Line(remember(remember { said("alone") }) { "b$n" })
    Line(remember(said("always")) { "c$n" })
    Screen(1).Show(); Screen(n).Show()
}
fun box() = recompose { Main(it) }
// CASE: interfacesRunOnlyWhenCalled
import tree.*
import androidx.compose.runtime.*
fun interface Sam { @Composable fun Draw(n: Int) }
@Composable fun Sams(n: Int, s: Sam) { log.add("Sams"); s.Draw(n) }
@Composable fun B1(p0: String) { log.add("B1"); Sams(p0.length) { g -> log.add("b1 $p0") } }
@Composable fun B2(p0: String) { log.add("B2"); Sams(3) { g -> log.add("b2 $p0"); Line("b2") } }
@Composable fun B3(p0: String) { log.add("B3"); Sams(3) { g -> log.add("b3 $p0 $g"); Line("b3 $g") } }
@Composable fun B4(p0: String) { log.add("B4"); Sams(3) { log.add("b4 $p0") } }
@Composable fun Main(model: Model) {
    val m0 = model.count(); val m1 = model.name(); val m2 = model.flag.value
    B1(m1); B2(m1); B3(m1); B4(m1)
}
fun box() = recompose { Main(it) }
