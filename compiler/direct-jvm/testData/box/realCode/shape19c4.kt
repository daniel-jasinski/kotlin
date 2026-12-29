// FILE: a.kt
class LA : VA { constructor(x: Int) : super(x); override fun getLam(): String? = null }
// FILE: VA.java
public class VA implements IL { public VA(int x) { }; public String getLam() { return ""; } public boolean isExternal() { return false; } }
// FILE: IL.java
public interface IL { boolean isExternal(); }
// FILE: box.kt
fun box() = "OK"
