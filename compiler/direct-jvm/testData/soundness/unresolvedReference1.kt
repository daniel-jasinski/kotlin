// K2: unresolved reference 'p'.
import p.q.HttpHandler
class H(private val h: HttpHandler) : com.sun.net.httpserver.HttpHandler { override fun handle(exchange: com.sun.net.httpserver.HttpExchange) {} }
