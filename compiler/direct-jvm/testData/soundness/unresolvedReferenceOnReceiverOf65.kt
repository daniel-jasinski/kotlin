// K2: unresolved reference 'aB' on receiver of type 'JU'.
fun f(j: JU) = j.urLs + j.urlPath + j.x + j.aB + j.a1B
// FILE: JU.java
public class JU { public String getURLs() { return "a"; } public String getURLPath() { return "a"; } public String getX() { return "a"; } public String getAB() { return "a"; } public String getA1B() { return "a"; } }
