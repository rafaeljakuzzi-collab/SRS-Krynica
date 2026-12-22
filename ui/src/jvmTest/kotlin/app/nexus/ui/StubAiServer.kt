package app.nexus.ui

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/** Offers one writing and one embedding model over real HTTP, and gives [answer] to every question. */
internal class StubAiServer : AutoCloseable {
    @Volatile var answer = "Hello"

    /** When set, replies wait until it is opened. */
    @Volatile var gate: CountDownLatch? = null

    @Volatile var modelsAsked = false
    @Volatile var lastChat = ""

    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).also {
        it.executor = executor
        it.createContext("/") { exchange ->
            val body = exchange.requestBody.readBytes().decodeToString()
            val reply = when (exchange.requestURI.path) {
                "/v1/models" -> {
                    modelsAsked = true
                    gate?.await()
                    """{"data":[{"id":"writer"},{"id":"text-embedder"}]}"""
                }
                "/v1/embeddings" -> """{"data":[{"index":0,"embedding":[1.0]}]}"""
                else -> {
                    lastChat = body
                    gate?.await()
                    val text = answer.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                    """{"choices":[{"message":{"content":"$text"},"finish_reason":"stop"}]}"""
                }
            }.toByteArray()
            exchange.sendResponseHeaders(200, reply.size.toLong())
            exchange.responseBody.use { stream -> stream.write(reply) }
        }
        it.start()
    }

    val address = "http://localhost:${server.address.port}"

    override fun close() {
        gate?.countDown()
        server.stop(0)
        executor.shutdownNow()
    }
}
