package samples.storage

object Keywords {
    val first = "easy"
    val last = "hard"
    val allowed: Set<String> = setOf(first,last)
    fun valid(value: String): Boolean = value in allowed
    fun missing(value: String): Boolean = value !in allowed
}
