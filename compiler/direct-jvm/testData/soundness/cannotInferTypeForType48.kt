// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class Tk
class C2 : N() { val a get() = findChildByType(Tk())!!; val b: PE? get() = findChildByType(Tk()); fun c() = findChildByType(Tk()) }
fun box() = "OK"
// FILE: PE.java
public interface PE { }
// FILE: N.java
import org.jetbrains.annotations.*;
public class N { @Nullable protected <T extends PE> T findChildByType(Tk e) { return null; } }
