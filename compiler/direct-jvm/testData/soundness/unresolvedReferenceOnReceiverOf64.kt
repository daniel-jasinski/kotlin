// K2: unresolved reference 'uRL' on receiver of type 'JU'.
fun f(j: JU) = j.uRL
// FILE: JU.java
public class JU { public String getURL() { return "a"; } }
