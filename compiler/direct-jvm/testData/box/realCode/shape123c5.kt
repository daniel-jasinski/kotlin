// FILE: J.java
public interface J { byte byteValue(); int intValue(); }
// FILE: b.kt
fun t(j: J) = j.byteValue() + j.intValue()
fun box() = "OK"
