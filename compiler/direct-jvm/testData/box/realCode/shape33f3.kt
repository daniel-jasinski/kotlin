// FILE: BT.java
public interface BT { <K, V> void record(java.util.Map<K, V> s, K k, V v); <K> void record(java.util.Map<K, Boolean> s, K k); 
  java.util.Map<Integer, Boolean> M = new java.util.HashMap<>(); }
// FILE: a.kt
import BT.M
fun f(b: BT, l: List<Int>) { b.record(M, l.first()); b.record(BT.M, 1, true); for (x in l) b.record(M, x) }
fun box(): String { f(object : BT { override fun <K, V> record(s: MutableMap<K, V>, k: K, v: V) { s[k] = v }; override fun <K> record(s: MutableMap<K, Boolean>, k: K) { s[k] = false } }, listOf(1, 2)); return if (M.toString() == "{1=false, 2=false}") "OK" else M.toString() }
