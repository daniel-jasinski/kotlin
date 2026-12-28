package sample.calc
fun select(value: String) = when (value) {
    "AaAa", "ac" -> 1
    "AaBB", "BB00" -> 2
    "BBAa" -> 3
    else -> 4
}
