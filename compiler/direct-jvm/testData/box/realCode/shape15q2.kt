// FILE: a.kt
class C2 : N() { fun a(): PE? = fc("") ; fun b(): PE = fc("")!! }
fun box() = "OK"
// FILE: PE.java
public interface PE { }
// FILE: N.java
import org.jetbrains.annotations.*;
public class N { @Nullable protected <T extends PE> T fc(@NotNull String e) { return null; } }
