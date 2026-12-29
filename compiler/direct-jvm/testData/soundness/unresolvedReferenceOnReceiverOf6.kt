// K2: unresolved reference 'length' on receiver of type 'Int'.
fun f(x: Any) { var c = x; c = "a"; c.length; c = 1; c.inc(); c.length }
