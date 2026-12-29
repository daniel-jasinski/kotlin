// FILE: a.kt
class C2 : N() { fun a(): PE? = fc("") }
fun box() = "OK"
// FILE: PE.java
public interface PE { }
// FILE: N.java
public class N { protected <T extends PE> T fc(String e) { return null; } }
