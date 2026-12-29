// K2: unresolved reference 'shortValue' on receiver of type 'J'.
// FILE: J.java
public abstract class J extends Number { public int intValue() { return 1; } public short shortValue() { return 1; } }
// FILE: b.kt
fun t(j: J) = j.shortValue()
