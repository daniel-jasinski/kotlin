// Where a null from Java is found: at a declaration, in each branch with an expected type, and never where Kotlin does not ask.

// FILE: J.java
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.function.Function;

public class J {
    public static String loose() { return null; }
    @NotNull public static String promised() { return null; }
    @Nullable public static String open() { return null; }
    public static <T, R> R pass(Function<T, R> f) { return f.apply(null); }
}

// FILE: main.kt
inline fun fails(f: () -> Unit): Boolean = try { f(); false } catch (e: NullPointerException) { true }

fun branches(first: Boolean): String = if (first) J.loose() else "b"
fun tried(): String = try { J.loose() } catch (e: NullPointerException) { "caught" }
fun chosen(x: Int): String = when (x) { 0 -> "zero"; else -> J.promised() }
fun compared(): Int = when (J.promised()) { "a" -> 1; else -> 2 }
fun ignored(): Int = when (J.promised()) { else -> 2 }

fun box(): String {
    if (!fails { val x = J.promised() }) return "declaration of a promised value"
    if (fails { val x = J.loose() }) return "declaration of a loose value"
    if (!fails { val x: String = J.loose() }) return "declaration with a type"
    if (!fails { branches(true) }) return "if"
    if (tried() != "caught") return "try"
    if (!fails { chosen(1) }) return "when"
    if (!fails { compared() }) return "string of when"
    if (ignored() != 2) return "when without conditions"
    if (J.open()?.length != null) return "nullable"
    if ("${J.loose()}" != "null") return "template"
    fun local(x: String) = x
    if (!fails { J.pass(::local) }) return "reference to a local function"
    if (!fails { J.pass { x: String -> x } }) return "lambda"
    return "OK"
}
