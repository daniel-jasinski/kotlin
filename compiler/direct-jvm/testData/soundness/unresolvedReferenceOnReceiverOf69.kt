// K2: unresolved reference 'URL' on receiver of type 'X'.
fun f() { X().URL }
// FILE: X.java
public class X { public String getURL() { return ""; } }
