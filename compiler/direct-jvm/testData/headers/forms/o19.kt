package forms.o19
fun f(e: java.util.concurrent.ExecutorService) = e.submit { 1 }
fun g(e: java.util.concurrent.ExecutorService) = e.submit { println() }
fun h(e: java.util.concurrent.ExecutorService, r: () -> Int) = e.submit(r)
