// FILE: a.kt
interface D { val annotations: Int; val isDel: Boolean }
interface P : D { fun q(): Int }
open class Impl : B() { override fun q() = annotations; fun r() = isDel }
class Impl2(d: D) : Impl(), P { override val isDel = false }
class Del(d: J) : J by d
fun box() = if (Impl().q() == 7 && Impl2(Impl()).q() == 7 && Del(J2()).annotations == 9 && !Impl2(Impl()).r()) "OK" else "no"
// FILE: B.java
public abstract class B implements P { public int getAnnotations() { return 7; } public boolean isDel() { return true; } }
// FILE: J.java
public interface J extends D { int getAnnotations(); }
// FILE: J2.java
public class J2 implements J { public int getAnnotations() { return 9; } public boolean isDel() { return true; } }
