package sample.invalid

fun Long.readLong(): Long = this

fun unsafe(receiver: Long?): Long = receiver.readLong()
