// K2: receiver type 'Array<out String>' contains out projection which prohibits the use of 'fun set(index: Int, val
fun f(c: Array<out String>) { c[0] = "" }
