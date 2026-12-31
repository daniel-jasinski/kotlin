// K2: this annotation is not applicable to target 'typealias'. Applicable targets: class, annotation class, propert
@RequiresOptIn annotation class O
@O typealias A = String
@OptIn(O::class) fun f(a: A) = a
