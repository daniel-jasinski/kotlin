package forms.f17
private fun Class<Any>.findName(name: String): String? = superclass.findName(name)
