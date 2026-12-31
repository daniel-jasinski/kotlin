// K2: symbol is declared in module 'java.base' which does not export package 'jdk.internal.misc'.
fun f(x: jdk.internal.misc.Unsafe) = x.hashCode()
