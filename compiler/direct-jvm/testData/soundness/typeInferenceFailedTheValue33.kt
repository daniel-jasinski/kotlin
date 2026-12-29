// K2: type inference failed. The value of the type parameter 'T' must be mentioned in input types (argument types, receiver type, or expected t...
fun a() = 1
fun c() = ""
fun u() = listOf(::c).indexOf(::a)
