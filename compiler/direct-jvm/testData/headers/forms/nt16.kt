package forms.nt16
fun f(v: () -> Int, w: Thread, l: List<Int>) = v == w && l == v
