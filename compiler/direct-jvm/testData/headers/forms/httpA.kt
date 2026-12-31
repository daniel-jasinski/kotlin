package forms.httpA
class H(private val h: (String) -> Int) : com.sun.net.httpserver.HttpHandler { override fun handle(exchange: com.sun.net.httpserver.HttpExchange) {} }
