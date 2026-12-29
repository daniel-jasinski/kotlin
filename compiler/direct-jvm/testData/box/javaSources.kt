// The declarations of Java sources next to Kotlin ones that use them, in both directions.

// FILE: p/Shape.java
package p;

import java.util.List;
import java.util.function.Function;

public abstract class Shape<T extends Comparable<T>> implements Named {
    public static final int LIMIT = 0x10 + (3 << 5);
    public static final String TEXT = "li" + "mit" + LIMIT;
    public static int counter;
    protected T value;
    private boolean open;

    protected Shape(T value) { this.value = value; }

    public T getValue() { return value; }
    public void setValue(T value) { this.value = value; }
    public boolean isOpen() { return open; }
    public void setOpen(boolean open) { this.open = open; }
    public abstract double area();
    public static <A, B> B map(A a, Function<? super A, ? extends B> f) { return f.apply(a); }
    @SafeVarargs public static <A> int count(A... all) { return all.length; }
    public static int sum(List<Integer> all) { int s = 0; for (int i : all) s += i; return s; }

    public enum Kind { ROUND, FLAT { @Override public int sides() { return 4; } }; public int sides() { return 0; } }
    public static class Holder { public String text = "field"; public class Inner { public String both() { return text + "!"; } } }
}

// FILE: p/Named.java
package p;

public interface Named {
    String PREFIX = "<";
    String getName();
    default String shown() { return PREFIX + getName() + ">"; }
}

// FILE: p/Point.java
package p;

public record Point(int x, String label) {
    public Point(int x) { this(x, "none"); }
}

// FILE: p/User.java
package p;

public class User extends q.Base {
    @Override public String greet(String who) { return super.greet(who) + "?"; }
    public static String use(q.Base b) { return b.greet("J") + q.Base.MAX + q.TopKt.top(2); }
}

// FILE: q/top.kt
package q

import p.Shape

open class Base {
    open fun greet(who: String): String = "hi $who"
    companion object { const val MAX = 7 }
}
fun top(x: Int): Int = x * 2

class Square(side: Int) : Shape<Int>(side) {
    override fun getName(): String = "square"
    override fun area(): Double = value.toDouble() * value
    fun grow() { value = value + 1; counter++ }
}

// FILE: main.kt
import p.*
import q.*

const val COPY = Shape.TEXT + Shape.LIMIT

fun kind(k: Shape.Kind): Int = when (k) {
    Shape.Kind.ROUND -> 1
    Shape.Kind.FLAT -> k.sides()
}

fun box(): String {
    val s = Square(3)
    s.grow()
    s.value = s.value + 1
    s.isOpen = true
    if (s.area() != 25.0 || !s.isOpen || Shape.counter != 1) return "square: ${s.area()} ${s.isOpen} ${Shape.counter}"
    if (s.shown() != "<square>") return s.shown()
    if (COPY != "limit112112") return COPY
    if (Shape.map(4) { it + 1 } != 5) return "map"
    if (Shape.map(3, ::top) != 6) return "reference"
    if (Shape.count("a", "b") + Shape.count(*arrayOf(1, 2, 3)) != 5) return "vararg"
    if (Shape.sum(listOf(1, 2, 3)) != 6) return "sum"
    if (kind(Shape.Kind.ROUND) + kind(Shape.Kind.FLAT) != 5) return "enum"
    val holder = Shape.Holder()
    holder.text += "s"
    if (holder.Inner().both() != "fields!") return "inner"
    val point = Point(1)
    if (point.x + point.x() != 2 || point.label != "none" || point != Point(1, "none")) return "record"
    if (User.use(User()) != "hi J?74") return User.use(User())
    val named = object : Named { override fun getName() = "o" }
    return if (named.shown() == "<o>") "OK" else named.shown()
}
