package forms.ni1
class C { private inline fun <T> a(b: () -> T): T = b(); internal inline fun <T> c(b: () -> T): T = a(b) }
