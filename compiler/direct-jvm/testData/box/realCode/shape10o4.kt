// FILE: a.kt
fun f(s: Set<ES>, e: ET) = s.contains(e)
fun g(s: Set<ES>, e: ET) = s.contains(e.up())
fun h(s: Set<ET>, e: ES) = s.contains(e.up())
fun box() = "OK"
// FILE: ET.java
public class ET { public ET up() { return null; } }
// FILE: ES.java
public class ES extends ET { }
