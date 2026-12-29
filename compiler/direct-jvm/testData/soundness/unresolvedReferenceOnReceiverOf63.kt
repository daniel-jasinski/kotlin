// K2: unresolved reference 'getAnns' on receiver of type 'AI'.
interface Ann { val anns: String }
class K : AI()
fun f(a: AI) = a.getAnns()
// FILE: AI.java
public abstract class AI implements Ann { public String getAnns() { return "x"; } }
