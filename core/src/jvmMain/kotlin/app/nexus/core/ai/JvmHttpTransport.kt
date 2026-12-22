package app.nexus.core.ai

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import java.io.IOException
import java.net.ConnectException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpConnectTimeoutException
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration
import kotlinx.coroutines.future.await

private val ConnectTimeout = Duration.ofSeconds(5)

/** Loading a model and answering can take minutes on a slow computer. */
private val AnswerTimeout = Duration.ofMinutes(10)

/** Cancelling the coroutine closes the connection, which also stops the model. */
internal class JvmHttpTransport(private val answerTimeout: Duration = AnswerTimeout) : HttpTransport {
    private val client by lazy {
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(ConnectTimeout)
            .proxy(HttpClient.Builder.NO_PROXY)
            .build()
    }

    override suspend fun send(url: String, body: String?): HttpReply {
        val request = HttpRequest.newBuilder(URI(url)).timeout(answerTimeout).apply {
            if (body != null) {
                header("Content-Type", "application/json")
                POST(HttpRequest.BodyPublishers.ofString(body))
            }
        }.build()
        try {
            val response = client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
            return HttpReply(response.statusCode(), response.body())
        } catch (failure: HttpConnectTimeoutException) {
            throw ProblemException(Problem.AI_NOT_RUNNING, cause = failure)
        } catch (failure: HttpTimeoutException) {
            throw ProblemException(Problem.AI_TIMEOUT, cause = failure)
        } catch (failure: ConnectException) {
            throw ProblemException(Problem.AI_NOT_RUNNING, cause = failure)
        } catch (failure: IOException) {
            throw ProblemException(Problem.AI_FAILED, failure.message.orEmpty(), failure)
        }
    }
}
