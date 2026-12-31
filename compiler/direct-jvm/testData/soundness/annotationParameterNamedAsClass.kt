// K2: default value of annotation parameter must be a compile-time constant.
annotation class bind<T>(val n: Int = 3)
annotation class Co(val bind: bind<*> = bind<Nothing>(), val k: Int = bind)
