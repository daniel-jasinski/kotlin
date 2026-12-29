// K2: class 'K' is not abstract and does not implement abstract member:
interface I { @Deprecated("x", level = DeprecationLevel.HIDDEN) fun g(): Int }
class K : I
