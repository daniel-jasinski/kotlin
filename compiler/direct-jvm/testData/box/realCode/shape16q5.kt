// FILE: a.kt
class C2 : N() { fun a(): PE? = fc(this) }
// FILE: PE.java
public interface PE { }
// FILE: N.java
public class N { protected <T extends PE> T fc(N e) { return null; } }
// FILE: box.kt
fun box() = "OK"
