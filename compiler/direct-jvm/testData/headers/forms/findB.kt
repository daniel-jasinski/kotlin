package forms.findB
private fun Class<Any>.findName(name: String): String? = superclass.findName(name)
