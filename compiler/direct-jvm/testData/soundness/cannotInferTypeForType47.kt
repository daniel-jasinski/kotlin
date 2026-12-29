// K2: cannot infer type for type parameter 'P'. Specify it explicitly.
class C : N() { fun a() = find(E1())!!.x; val b get() = find(E1()); fun c(): String? = find(E1())?.y; val d: S1? get() = find(E1()) }
class S1 : S0(); open class S0 { val x = 1; val y = "y" }
fun box() = "OK"
// FILE: E1.java
public class E1 { }
// FILE: N.java
import org.jetbrains.annotations.*;
public class N { @Nullable protected <P extends S0> P find(E1 e) { return null; } }
