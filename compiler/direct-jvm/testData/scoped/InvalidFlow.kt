package sample.rejected
fun unsafe(text: String?, other: String?): Int {
    text ?: other
    return text.length
}
