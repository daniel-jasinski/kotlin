// FILE: Tr.java
import org.jetbrains.annotations.*;
public interface Tr { <D extends CharSequence> void br(@NotNull StringBuilder b, @NotNull java.util.List<D> l); static <D extends CharSequence> java.util.List<D> gr(java.util.Set<D> s) { return new java.util.ArrayList<>(s); } }
// FILE: a.kt
fun f(t: Tr, b: StringBuilder, l: List<*>, s: Set<*>) { val z = l as List<CharSequence>; t.br(b, z) }
fun g(t: Tr, b: StringBuilder, l: List<CharSequence>) { t.br(b, l) }
fun h(t: Tr, b: StringBuilder, l: List<out CharSequence>) { t.br(b, l) }
fun i(l: Set<out CharSequence>): Int { val x = Tr.gr(l); return x.size }
fun j(t: Tr, b: StringBuilder, l: MutableList<out CharSequence>) { t.br(b, l) }
fun k(t: Tr, b: StringBuilder, l: MutableList<*>) { @Suppress("UNCHECKED_CAST") t.br(b, l as MutableList<out CharSequence>) }
fun box() = if (i(setOf("a")) == 1) "OK" else "no"
