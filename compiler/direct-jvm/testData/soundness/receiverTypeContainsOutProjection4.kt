// K2: receiver type 'Array<out String?>' contains out projection which prohibits the use of 'fun set(index: Int, va
fun f(a: Array<out String?>) { for (i in a.indices) a[i] = "x" }
