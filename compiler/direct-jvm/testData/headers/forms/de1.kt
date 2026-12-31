package forms.de1
import java.util.concurrent.*
fun ExecutorService.w() = object : ExecutorService by this {
  override fun execute(command: Runnable) { this@w.execute { command.run() } }
  override fun <T> submit(task: Callable<T>) = this@w.submit(Callable<T> { task.call() })
  override fun <T> submit(task: Runnable, result: T) = this@w.submit({ task.run() }, result)
  override fun submit(task: Runnable) = this@w.submit { task.run() }
  override fun <T> invokeAll(tasks: Collection<Callable<T>>) = this@w.invokeAll(tasks.map { t -> Callable<T> { t.call() } })
}
