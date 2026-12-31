package forms.nb2
fun r(x: StringBuilder): Int { x.apply { return length } }
fun r2(x: StringBuilder): Int { x.run { return length } }
fun r3(x: StringBuilder): Int { with(x) { return length } }
fun r4(x: StringBuilder): Int { x.also { return it.length } }
