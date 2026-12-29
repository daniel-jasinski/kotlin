// K2: class 'K' is not abstract and does not implement abstract member 'run'.
// FILE: J.java
public abstract class J { public abstract void run(); public void stop() {} }
// FILE: a.kt
class K : J()
