// K2: symbol is declared in module 'java.base' which does not export package 'sun.nio.ch'.
fun f(x: sun.nio.ch.Interruptible) = x.hashCode()
