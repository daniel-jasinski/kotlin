// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class C2 : N() { fun a() { fc("") } }
// FILE: PE.java
public interface PE { }
// FILE: N.java
public class N { protected <T extends PE> T fc(String e) { return null; } }
