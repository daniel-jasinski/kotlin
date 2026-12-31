// K2: argument type mismatch: actual type is 'String.(Int) -> ??? (Unknown lambda return type)', but 'String.() ->
fun f(b: Boolean) = if (b) { fun String.(x: Int) = x } else { { x -> x + 1 } }
