package app.nexus.core

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/** Answers like Ollama or LM Studio, over real HTTP. */
internal class FakeAiServer : AutoCloseable {
    /** The replies to chat requests, in order. The last one is repeated. */
    var answers: List<String> = listOf("Hello")

    /** When set, every request fails with this status and body. */
    var failure: Pair<Int, String>? = null
    var delayMs = 0L

    /** Each entry is a meaning, written as words separated by `|`. Texts with any of its words are close to each other. */
    var vocabulary: List<String> = emptyList()

    val requests = mutableListOf<Pair<String, String>>()
    val chats: List<String> get() = requests.filter { it.first == "/v1/chat/completions" }.map { it.second }
    val embeddings: List<String> get() = requests.filter { it.first == "/v1/embeddings" }.map { it.second }

    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).also {
        it.executor = executor
        it.createContext("/") { exchange ->
            val body = exchange.requestBody.readBytes().decodeToString()
            val (status, reply) = synchronized(requests) {
                requests += exchange.requestURI.path to body
                failure ?: (200 to replyTo(exchange.requestURI.path, body))
            }
            Thread.sleep(delayMs)
            val bytes = reply.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { stream -> stream.write(bytes) }
        }
        it.start()
    }

    val address = "http://localhost:${server.address.port}"

    private fun replyTo(path: String, body: String): String = when (path) {
        "/v1/models" -> """{"object":"list","data":[{"id":"writer"},{"id":"embedder"}]}"""
        "/v1/chat/completions" -> {
            val answer = answers.getOrElse(chats.size - 1) { answers.last() }
            """{"choices":[{"message":{"role":"assistant","content":${quoted(answer)}},"finish_reason":"stop"}]}"""
        }
        else -> {
            val texts = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(body.substringAfter("\"input\":[")).map { it.groupValues[1] }
            texts.withIndex().joinToString(",", """{"data":[""", "]}") { (index, text) ->
                val vector = vocabulary.map { meaning -> if (meaning.split('|').any { it in text }) 1 else 0 } + 0.1
                """{"index":$index,"embedding":$vector}"""
            }
        }
    }

    private fun quoted(text: String) =
        "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    override fun close() {
        server.stop(0)
        executor.shutdownNow()
    }
}
