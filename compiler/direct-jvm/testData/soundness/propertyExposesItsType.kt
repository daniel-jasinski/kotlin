// K2: 'internal' property exposes its 'protected (in B)' type 'P'.
internal open class A { protected class I { fun g(p: I) {} } }
open class B internal constructor() { protected class P; internal val x: P? = null }
