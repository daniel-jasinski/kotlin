package sample.client

import sample.dependency.matches

object Choices {
    fun accepts(value: String): Boolean = matches(value, "x", "y")
}

fun matchesAny(value: String): Boolean = matches(value, "x", "y")
