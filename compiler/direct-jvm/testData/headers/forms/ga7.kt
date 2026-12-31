package forms.ga7
fun f(x: Collection<String>?) = (x as? List)?.get(0)?.length
fun g(x: Collection<String>) = (x as List).get(0).length
