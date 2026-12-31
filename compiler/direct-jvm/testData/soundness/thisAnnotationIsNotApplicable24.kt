// K2: this annotation is not applicable to target 'top level function'. Applicable targets: expression
fun h(): () -> Nothing = { throw Error() }
@JvmSerializableLambda fun g() = 1
val x = @JvmSerializableLambda { throw Error() }
