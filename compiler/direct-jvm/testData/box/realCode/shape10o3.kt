// FILE: a.kt
fun f(e: ET) = e.up().let { it is KS && it.ps?.contains(e) == true }
fun f1(e: ET) = e.up().let { it is KS && it.ps!!.contains(e) }
fun f2(e: ET, k: KS) = k.ps!!.contains(e)
fun box() = "OK"
// FILE: ET.java
public class ET { public ET up() { return null; } }
// FILE: KS.java
import org.jetbrains.annotations.*;
import java.util.*;
public class KS extends ET { @Nullable public List<ES> getPs() { return null; } }
// FILE: ES.java
public class ES extends ET { }
