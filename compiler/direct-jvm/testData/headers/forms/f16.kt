package forms.f16
private fun Class<Any>.findName(name: String): String? = superclass?.findName(name)
