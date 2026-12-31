package forms.se3
fun f(c: java.util.Comparator<String>) = c
fun g() = f(String::compareTo)
