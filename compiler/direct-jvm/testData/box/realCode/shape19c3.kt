// FILE: a.kt
class LA : VA { constructor(x: Int) : super(x); companion object { @JvmField val EA: Array<LA> = emptyArray() } }
// FILE: VA.java
public class VA { public static final VA[] EA = new VA[0]; public VA(int x) { } }
// FILE: box.kt
fun box() = "OK"
