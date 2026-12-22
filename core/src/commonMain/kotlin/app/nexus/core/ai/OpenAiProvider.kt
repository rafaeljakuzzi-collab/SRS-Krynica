package app.nexus.core.ai

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

private const val MAX_DETAIL_LENGTH = 300

/** Enough for 20 quiz questions with the thinking before them. Small models sometimes repeat themselves without end. */
private const val MAX_ANSWER_TOKENS = 8_000

/** Speaks the HTTP interface that OpenAI introduced and that Ollama, LM Studio and others also offer. */
internal class OpenAiProvider(private val transport: HttpTransport) : AiProvider {
    override suspend fun models(address: String): List<String> = reading {
        val reply = request(address, "models", body = null, model = "")
        // Ollama sends null instead of an empty list.
        val models = reply.getValue("data") as? JsonArray ?: return@reading emptyList()
        models.map { it.text("id") }.sorted()
    }

    override suspend fun chat(
        address: String,
        model: String,
        messages: List<AiMessage>,
        schema: JsonObject?,
    ): String {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", MAX_ANSWER_TOKENS)
            putJsonArray("messages") {
                messages.forEach {
                    addJsonObject {
                        put("role", it.role.name.lowercase())
                        put("content", it.text)
                    }
                }
            }
            if (schema != null) {
                putJsonObject("response_format") {
                    put("type", "json_schema")
                    putJsonObject("json_schema") {
                        put("name", "answer")
                        put("strict", true)
                        put("schema", schema)
                    }
                }
            }
        }
        val answer = reading {
            val choice = request(address, "chat/completions", body, model).getValue("choices").jsonArray.first()
            // An answer that was cut off is not usable.
            if (choice.jsonObject["finish_reason"]?.jsonPrimitive?.contentOrNull == "length") "" else {
                choice.jsonObject.getValue("message").text("content")
            }
        }
        return Thoughts.replace(answer, "").trim().ifEmpty { throw ProblemException(Problem.AI_ANSWER_UNUSABLE) }
    }

    override suspend fun embed(address: String, model: String, texts: List<String>): List<FloatArray> = reading {
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("input") { texts.forEach { add(it) } }
        }
        val data = request(address, "embeddings", body, model).getValue("data").jsonArray
        val vectors = data.sortedBy { it.jsonObject.getValue("index").jsonPrimitive.int }.map { item ->
            item.jsonObject.getValue("embedding").jsonArray.map { it.jsonPrimitive.float }.toFloatArray()
        }
        require(vectors.size == texts.size && vectors.all { it.isNotEmpty() }) { "Unexpected number of vectors" }
        vectors
    }

    private suspend fun request(address: String, path: String, body: JsonObject?, model: String): JsonObject {
        val reply = transport.send("$address/v1/$path", body?.toString())
        if (reply.status !in 200..299) throw problemOf(reply, model)
        return Json.parseToJsonElement(reply.body).jsonObject
    }

    /** The programs describe their errors only in English sentences, so the words decide what went wrong. */
    private fun problemOf(reply: HttpReply, model: String): ProblemException {
        val message = errorMessage(reply.body)
        fun mentions(vararg words: String) = words.any { message.contains(it, ignoreCase = true) }
        return when {
            mentions("memory", "insufficient system resources") -> ProblemException(Problem.AI_OUT_OF_MEMORY)
            mentions("no models loaded", "not found") && model.isNotEmpty() ->
                ProblemException(Problem.AI_MODEL_MISSING, model)
            else -> ProblemException(Problem.AI_FAILED, "HTTP ${reply.status} ${message.take(MAX_DETAIL_LENGTH)}".trim())
        }
    }

    private fun errorMessage(body: String): String = try {
        when (val error = Json.parseToJsonElement(body).jsonObject["error"]) {
            is JsonObject -> error.text("message")
            null -> body
            else -> error.jsonPrimitive.content
        }
    } catch (_: IllegalArgumentException) {
        // Not JSON, so the text itself is the best description there is.
        body
    }

    /** Whatever is wrong with the form of a reply, the user needs to know only that it cannot be used. */
    private inline fun <T> reading(block: () -> T): T = try {
        block()
    } catch (problem: ProblemException) {
        throw problem
    } catch (failure: IllegalArgumentException) {
        throw ProblemException(Problem.AI_ANSWER_UNUSABLE, cause = failure)
    } catch (failure: NoSuchElementException) {
        throw ProblemException(Problem.AI_ANSWER_UNUSABLE, cause = failure)
    }
}

private fun JsonElement.text(name: String): String = jsonObject.getValue(name).jsonPrimitive.content

/** Some models write what they think in front of the answer. */
private val Thoughts = Regex("^\\s*<think>[\\s\\S]*?</think>")
