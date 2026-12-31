// K2: 'val' cannot be reassigned.
fun box(): String { val x: Int; var n = 0; do { n++ } while (run { x = n; false }); return x.toString() }
