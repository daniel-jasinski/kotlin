// FILE: T.java
public class T { private static class S extends Number { public int intValue() { return 1; } public long longValue() { return 1; } public float floatValue() { return 1; } public double doubleValue() { return 1; } }
 public static final Number N = new S(); public static final S Q = new S();
 public static String r(@org.jetbrains.annotations.Nullable Number n) { return "OK"; }
 @org.jetbrains.annotations.NotNull public T u(@org.jetbrains.annotations.Nullable Number n) { return this; } }
// FILE: a.kt
fun box() = T.r(T.N).also { T().u(T.N).u(null) }
