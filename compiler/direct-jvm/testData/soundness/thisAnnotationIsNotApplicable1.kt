// K2: this annotation is not applicable to target 'typealias'. Applicable targets: class, annotation class, propert
annotation class M(val x: Int = 0)
@M(3) typealias A = String
