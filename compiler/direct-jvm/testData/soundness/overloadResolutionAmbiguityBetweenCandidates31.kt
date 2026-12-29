// K2: overload resolution ambiguity between candidates
// FILE: W.java
public class W { public static class E { } public static String E() { return ""; } }
// FILE: b.kt
fun t() = W.E()
