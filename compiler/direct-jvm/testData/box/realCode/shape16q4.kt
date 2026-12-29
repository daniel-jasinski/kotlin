// FILE: a.kt
class C2 : N() { fun a(): PE? { val x: PE? = fc(""); return x } }
// FILE: PE.java
public interface PE { }
// FILE: N.java
public class N { protected <T extends PE> T fc(String e) { return null; } }
// FILE: box.kt
fun box() = "OK"
