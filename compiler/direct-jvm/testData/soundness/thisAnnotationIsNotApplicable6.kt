// K2: this annotation is not applicable to target 'top level property with backing field'. Applicable targets: expression
@JvmSerializableLambda val f = { 1 }
fun t() { run @JvmSerializableLambda { } }
