// K2: class 'K' is not abstract and does not implement abstract member:
// FILE: j/C.java
package j;
import java.util.*; import java.util.function.*; import org.jspecify.annotations.*;
public class C<T> {
  T t; public C(T t) { this.t = t; }
  public T get() { return t; }
  public @Nullable T maybe() { return null; }
  public static <X> X id(X x) { return x; }
  public static <X> List<X> list(X x) { return new ArrayList<>(List.of(x)); }
  public static <X extends @Nullable Object> List<X> nlist(X x) { List<X> l = new ArrayList<>(); l.add(x); return l; }
  public static <X> X make(Class<X> c) throws Exception { return c.getDeclaredConstructor().newInstance(); }
  public static String s(String s) { return s == null ? "null!" : s; }
  public static @Nullable String ns(@Nullable String s) { return s; }
  public static List raw(List l) { return l; }
  public static Class rawClass() { return String.class; }
  public static List<?> star() { return List.of(1, "a"); }
  public static Map<String, @Nullable Integer> map() { Map<String, Integer> m = new HashMap<>(); m.put("a", null); return m; }
  public static <A, B> Function<A, B> fn(Function<A, B> f) { return f; }
  public static String bad() { return null; }
  public String f = "f"; public @Nullable String g; public String[] arr = {"x"};
  public static String join(String... s) { return String.join(",", s); }
}
// FILE: j/I.java
package j;
import org.jspecify.annotations.*;
public interface I<T> { T one(T t); @Nullable String two(String s, @Nullable T t); }
// FILE: j/N.java
package j;
import org.jspecify.annotations.*;
public class N<T extends @Nullable Object> { public T t; public N(T t) { this.t = t; } public T get() { return t; } }
// FILE: j/package-info.java
@org.jspecify.annotations.NullMarked package j;
// FILE: main.kt
import j.*
class K : I<String> { override fun one(t: String?): String? = t; override fun two(s: String, t: String?): String? = t }
