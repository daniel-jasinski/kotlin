// WITH_STDLIB
// MODULE: lib
// FILE: org/jspecify/annotations/Nullable.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE_USE}) public @interface Nullable {}
// FILE: org/jspecify/annotations/NonNull.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE_USE}) public @interface NonNull {}
// FILE: org/jspecify/annotations/NullMarked.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.PACKAGE, ElementType.MODULE}) public @interface NullMarked {}
// FILE: org/jspecify/annotations/NullUnmarked.java
package org.jspecify.annotations;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.PACKAGE, ElementType.MODULE}) public @interface NullUnmarked {}
// FILE: j/Box.java
package j;
public class Box<T> { public T value; public Box(T t) { value = t; } public T get() { return value; } }
// FILE: j/NullBox.java
package j;
import org.jspecify.annotations.*;
@NullMarked public class NullBox<T extends @Nullable Object> { public T value; public NullBox(T t) { value = t; } public T get() { return value; } }
// FILE: j/Above.java
package j;
import org.jspecify.annotations.*;
import java.util.*;
@NullMarked public interface Above<T> { String strict(String s, @Nullable String t); T own(T t); List<String> all(List<@Nullable String> l); @Nullable String maybe(); }
// FILE: j/Marked.java
package j;
import org.jspecify.annotations.*;
import java.util.*;
import java.util.function.*;
@NullMarked public class Marked<T> implements Above<T> {
    public String strict(String s, @Nullable String t) { return s + t; }
    public T own(T t) { return t; }
    public List<String> all(List<@Nullable String> l) { return List.of("a"); }
    public @Nullable String maybe() { return null; }
    public Box<?> wild() { return new Box<>("w"); }
    public NullBox<?> nullWild() { return new NullBox<>("n"); }
    @NullUnmarked public String loose(String s) { return s; }
    @NullUnmarked public Box<?> looseWild() { return new Box<>("lw"); }
    @NullUnmarked public static <X extends @Nullable Object> X same(X x) { return x; }
    @NullUnmarked public static <X> X rather(X x) { return x; }
    @NullUnmarked public @NonNull String said(@Nullable String s, String t) { return "said"; }
    @NullUnmarked public static class Inside<T> implements Above<T> {
        public String strict(String s, String t) { return s + t; }
        public T own(T t) { return t; }
        public List<String> all(List<String> l) { return l; }
        public String maybe() { return "maybe"; }
        public String field = "f";
        public Box<?> wild() { return new Box<>("iw"); }
        public Box<? extends CharSequence> bounded() { return new Box<>("ib"); }
        public NullBox<?> nullWild() { return new NullBox<>("in"); }
        public Map<String, List<String>> deep(Map<String, ? extends Number> m) { return new HashMap<>(); }
        public Function<String, String> function() { return x -> x + "!"; }
        @NullMarked public String again(String s) { return s; }
        public class Deeper { public String deep(String s) { return s; } }
    }
    @NullMarked @NullUnmarked public static class Both { public String both(String s) { return s; } }
}
// FILE: j/Plain.java
package j;
import java.util.*;
public class Plain<T> extends Marked.Inside<T> {
    public String strict(String s, String t) { return s; }
    public T own(T t) { return t; }
    public List<String> all(List<String> l) { return l; }
    @org.jspecify.annotations.NullMarked public static <X> X marked(X x) { return x; }
    public NullBox<?> plainWild() { return new NullBox<>("pw"); }
}
// MODULE: main(lib)
// FILE: main.kt
import j.*

val marked = Marked<String>()
val inside = Marked.Inside<String>()
val plain = Plain<String>()

val a1 = marked.strict("x", null)
val a2 = marked.own("x")
val a3 = marked.all(listOf(null))
val a4 = marked.maybe()
val a5 = marked.wild()
val a6 = marked.wild().get()
val a7 = marked.nullWild()
val a8 = marked.nullWild().get()
val a9 = marked.loose(null)
val b1 = marked.looseWild()
val b2 = marked.looseWild().get()
val b3 = Marked.same<String?>(null)
val b5 = Marked.rather("r")
val b6 = Plain.marked("r")
val b7 = Plain.marked<String?>(null)
val b4 = marked.said(null, null)
val c1 = inside.strict(null, null)
val c2 = inside.own("y")
val c3 = inside.all(listOf("q"))
val c4 = inside.maybe()
val c5 = inside.field
val c6 = inside.wild()
val c7 = inside.wild().value
val c8 = inside.bounded()
val c9 = inside.bounded().get()
val d1 = inside.nullWild()
val d2 = inside.nullWild().get()
val d3 = inside.deep(mutableMapOf<String?, Int?>("a" to 1))
val d4 = inside.function()
val d5 = inside.function().apply("f")
val d6 = inside.again("g")
val d7 = inside.Deeper().deep(null)
val d8 = Marked.Both().both("b")
val e1 = plain.strict("p", null)
val e2 = plain.own("p")
val e3 = plain.all(listOf("p"))
val e4 = plain.maybe()
val e5 = plain.plainWild()
val e6 = plain.plainWild().get()

class Mine : Marked.Inside<Int>() {
    override fun strict(s: String?, t: String?): String? = null
    override fun maybe(): String? = null
}

class Other : Marked.Inside<Int>() {
    override fun strict(s: String, t: String): String = s
    override fun maybe(): String = "m"
}

fun box(): String {
    val length = a9?.length ?: inside.maybe().length + inside.field.length
    if (length != 6) return "length $length"
    val all = listOf<Any?>(a1, a2, a3, a4, a6, a8, a9, b2, b3, b4, c1, c2, c3, c4, c5, c7, c9, d2, d3, d5, d6, d7, d8, e1, e2, e3, e4, e6, Mine().maybe(), Other().maybe())
    return if (all.toString() == "[xnull, x, [a], null, w, n, null, lw, null, said, nullnull, y, [q], maybe, f, iw, ib, in, {}, f!, g, null, b, p, p, [p], maybe, pw, null, m]") "OK" else all.toString()
}
