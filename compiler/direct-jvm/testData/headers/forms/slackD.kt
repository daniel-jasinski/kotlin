package forms.slackD
fun interface CP { fun q(): String }
fun h(p: () -> String?) = 1
fun h(p: CP) = 2
fun f() = h { "" }
fun g(x: () -> String) = h(x)
