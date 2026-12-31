package forms.pm2
fun <T, R> pl(f: (T) -> R) = f
fun d(p: Int) = pl<Int, Int>(p::plus)
