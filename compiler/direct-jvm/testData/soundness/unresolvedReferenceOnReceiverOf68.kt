// K2: unresolved reference 'uRL' on receiver of type 'X'.
fun f() { X().uRL }
// FILE: X.java
public class X { public String getURL() { return ""; } }
