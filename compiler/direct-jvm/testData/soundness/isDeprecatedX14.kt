// K2: 'constructor(): DD' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) class DD { fun x() = DD(); companion object { val z = 1 } }
@Deprecated("x", level = DeprecationLevel.ERROR) fun u(d: DD): DD = DD().x()
@Deprecated("x", level = DeprecationLevel.ERROR) class D2(val m: String) { override fun toString(): String = "$m" + DD.z; class In { fun f(d: DD) = u(d) } }
@Suppress("DEPRECATION_ERROR") fun k() = DD::class.java
