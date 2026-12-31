package forms.dl4
import java.util.concurrent.*
fun w(e: ExecutorService) = object { fun <T> s(task: Callable<T>) = e.submit(task) }
