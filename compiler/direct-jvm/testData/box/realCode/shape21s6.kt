// FILE: a.kt
class I : SF { override fun nm(o: String?, ex: Array<out String>?): String = "" }
// FILE: SF.java
public interface SF { String nm(String o, String[] ex); }
// FILE: box.kt
fun box() = "OK"
