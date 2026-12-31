// K2: initializer type mismatch: expected 'String', actual 'String?'. It knows the annotation by its full name without the class.
// FILE: J.java
 public class J { public static @javax.annotation.Nullable String f() { return "x"; } public static void g(@javax.annotation.Nonnull String s) { } }
// FILE: a.kt
fun t() { val x: String = J.f() }
