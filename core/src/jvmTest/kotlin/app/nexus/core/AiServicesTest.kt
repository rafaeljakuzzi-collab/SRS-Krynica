package app.nexus.core

import app.nexus.core.ai.AiMessage
import app.nexus.core.ai.AiRole
import app.nexus.core.ai.AiSettings
import app.nexus.core.ai.CardKind
import app.nexus.core.ai.JvmHttpTransport
import app.nexus.core.ai.KeyConcept
import app.nexus.core.ai.OpenAiProvider
import app.nexus.core.ai.checkCitations
import app.nexus.core.ai.combine
import app.nexus.core.ai.spread
import app.nexus.core.ai.toBytes
import app.nexus.core.ai.toVector
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardSource
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.core.lessons.PartRange
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import java.nio.file.Path
import java.sql.DriverManager
import java.time.Duration
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

@OptIn(ExperimentalPathApi::class)
class AiServicesTest {
    private val directory: Path = createTempDirectory("nexus-ai")
    private val core = openNexusCore(directory.resolve("data").resolve("nexus.db"))
    private val ai = assertNotNull(core.ai)
    private val server = FakeAiServer()

    @AfterTest
    fun cleanUp() {
        server.close()
        core.close()
        directory.deleteRecursively()
    }

    @Test
    fun `lists the models and remembers the choice`() = runBlocking {
        assertEquals(listOf("embedder", "writer"), ai.manager.models(server.address))

        ai.manager.save(AiSettings(" ${server.address.removePrefix("http://")}/v1/ ", "writer", "embedder"))

        assertEquals(AiSettings(server.address, "writer", "embedder"), ai.manager.settings())
    }

    @Test
    fun `refuses what is not an address`() = runBlocking {
        for (address in listOf("", "file:///c:/x", "http://user:pass@host", "http://host/path?x=1", "two words")) {
            assertProblem(Problem.AI_ADDRESS_INVALID) { ai.manager.save(AiSettings(address)) }
        }
    }

    @Test
    fun `knows when texts would leave this computer`() {
        for (address in listOf("http://localhost:1234", "127.0.0.1:11434", "http://[::1]:1234/")) {
            assertTrue(AiSettings(address).staysOnThisComputer, address)
        }
        for (address in listOf("http://192.168.0.5:1234", "https://example.com", "http://localhost.example.com")) {
            assertFalse(AiSettings(address).staysOnThisComputer, address)
        }
    }

    @Test
    fun `says what is wrong with the AI program`() = runBlocking {
        assertProblem(Problem.AI_MODEL_NOT_CHOSEN) { ask() }
        connect()

        val failures = mapOf(
            // Ollama
            404 to """{"error":{"message":"model 'writer' not found","type":"not_found_error"}}""" to Problem.AI_MODEL_MISSING,
            500 to """{"error":{"message":"model requires more system memory (9 GiB) than is available"}}""" to Problem.AI_OUT_OF_MEMORY,
            // LM Studio
            400 to """{"error":{"message":"No models loaded. Please load a model."}}""" to Problem.AI_MODEL_MISSING,
            500 to "Something else" to Problem.AI_FAILED,
            200 to "not JSON" to Problem.AI_ANSWER_UNUSABLE,
            200 to """{"choices":[]}""" to Problem.AI_ANSWER_UNUSABLE,
        )
        for ((reply, problem) in failures) {
            server.failure = reply
            assertProblem(problem) { ask() }
        }

        server.close()
        assertProblem(Problem.AI_NOT_RUNNING) { ask() }
    }

    @Test
    fun `limits the length of an answer and refuses one that was cut off`() = runBlocking {
        connect()
        ask()
        assertTrue(""""max_tokens":""" in server.chats.single())

        server.failure = 200 to """{"choices":[{"message":{"content":"Half an ans"},"finish_reason":"length"}]}"""
        assertProblem(Problem.AI_ANSWER_UNUSABLE) { ask() }
    }

    @Test
    fun `gives up when the answer takes too long`() = runBlocking {
        server.delayMs = 2_000
        val impatient = OpenAiProvider(JvmHttpTransport(answerTimeout = Duration.ofMillis(200)))

        assertProblem(Problem.AI_TIMEOUT) {
            impatient.chat(server.address, "writer", listOf(AiMessage(AiRole.USER, "Hi")))
        }
    }

    @Test
    fun `can be stopped while the model is working`() = runBlocking {
        connect()
        server.delayMs = 20_000
        val work = launch { ask() }
        while (server.chats.isEmpty()) delay(10)

        withTimeout(5.seconds) { work.cancelAndJoin() }
    }

    @Test
    fun `answers from the closest texts and names the cited sources`() = runBlocking {
        connect(embeddingModel = "embedder")
        import("rome.txt", "Romulus founded the city.")
        import("space.txt", "Saturn has rings.")
        server.vocabulary = listOf("Romulus", "Saturn", "planet")
        server.answers = listOf("<think>hmm</think> Saturn has rings [2], see also [9].")

        val answer = ai.assistant.answer("Which planet like Saturn has rings?")

        assertEquals("Saturn has rings [1], see also.", answer.text)
        assertEquals(listOf(1 to "space"), answer.sources.map { it.number to it.documentTitle })
        val request = server.chats.single()
        assertTrue(request.indexOf("Saturn has rings.") in 0..<request.indexOf("Romulus founded"))

        ai.assistant.answer("And Romulus?")
        assertEquals(3, server.embeddings.size, "Vectors of the documents must be calculated once")
    }

    @Test
    fun `finds texts by meaning when no word matches`() = runBlocking {
        connect(embeddingModel = "embedder")
        import("a.txt", "Romulus founded the city.")
        import("b.txt", "Saturn has rings.")
        import("c.txt", "Bread needs yeast.")
        server.vocabulary = listOf("Romulus", "Saturn|astronomy", "yeast")

        ai.assistant.answer("What about astronomy?")

        assertTrue("[1]\\nSaturn" in server.chats.single(), server.chats.single())
    }

    @Test
    fun `finds texts by word when there is no embedding model`() = runBlocking {
        connect()
        import("rzym.txt", "Założycielem Rzymu był Romulus.")
        import("inne.txt", "Saturn ma pierścienie.")
        server.answers = listOf("Romulus [1].")

        val answer = ai.assistant.answer("Kto był założycielem miasta?")

        assertEquals(listOf("rzym"), answer.sources.map { it.documentTitle })
        assertFalse("Saturn" in server.chats.single())
        assertEquals(emptyList(), server.embeddings)
    }

    @Test
    fun `explains without documents when asked to`() = runBlocking {
        connect()
        import("rome.txt", "Romulus founded the city.")
        server.answers = listOf("A list keeps order [1].")

        val answer = ai.assistant.answer("What is Romulus?", useDocuments = false)

        assertEquals(emptyList(), answer.sources)
        assertFalse("founded" in server.chats.single())
    }

    @Test
    fun `does not find text of a deleted document`() = runBlocking {
        connect(embeddingModel = "embedder")
        import("rome.txt", "Romulus founded the city.")
        server.vocabulary = listOf("Romulus")
        server.answers = listOf("Yes [1].")
        assertEquals(1, ai.assistant.answer("Romulus?").sources.size)

        assertEquals(1, storedVectors())

        core.documents.delete(core.documents.documents().single().id)

        assertEquals(0, storedVectors())
        assertEquals(emptyList(), ai.assistant.answer("Romulus?").sources)
        assertFalse("founded" in server.chats.last())
    }

    @Test
    fun `summarizes a long document in steps`() = runBlocking {
        connect()
        val id = import("long.txt", "word ".repeat(3_000))
        server.answers = listOf(
            """{"summary":"First","concepts":[]}""",
            """{"summary":"Second","concepts":[]}""",
            """{"summary":"Third","concepts":[]}""",
            """{"summary":"All","concepts":[{"name":"Word","explanation":"A unit."}]}""",
        )
        val progress = mutableListOf<Pair<Int, Int>>()

        val analysis = ai.analysis.analyze(id) { done, total -> progress += done to total }

        assertEquals("All", analysis.summary)
        assertEquals(listOf(KeyConcept("Word", "A unit.")), analysis.concepts)
        assertEquals(listOf(0 to 4, 1 to 4, 2 to 4, 3 to 4), progress)
        assertTrue(listOf("First", "Second", "Third").all { it in server.chats.last() })
    }

    @Test
    fun `writes flashcards that remember their source`() = runBlocking {
        connect()
        val id = import("rome.txt", "Romulus founded the city.")
        server.answers = listOf(
            """Here you are: {"cards":[
                {"question":"Who founded Rome?","answer":"Romulus","source":1},
                {"question":"who founded rome?","answer":"Romulus","source":1},
                {"question":"","answer":"x","source":1},
                {"question":"When?","answer":"Long ago","source":7}]}""",
        )

        val cards = ai.cards.generate(id, CardKind.FLASHCARD, count = 5)

        assertEquals(listOf("Who founded Rome?" to true, "When?" to true), cards.map { it.content.front to (it.source != null) })
        core.flashcards.create(cards[0].content, topicId = null, sourcePartId = cards[0].source?.id)
        val studied = assertNotNull(core.flashcards.session(Clock.System.now()).card).card
        assertEquals(CardSource("rome", null), studied.source)
    }

    @Test
    fun `finds the source of a card by its words`() = runBlocking {
        connect()
        val id = import("long.txt", "Romulus founded the city. " + "word ".repeat(500) + "Saturn has rings.")
        val parts = core.documents.parts(id)
        assertTrue(parts.size > 1)
        server.answers = listOf(
            """{"cards":[{"question":"Which planet has rings?","answer":"Saturn"},{"question":"Who founded it?","answer":"Romulus"},
                {"question":"Why?","answer":"No"}]}""",
        )

        val cards = ai.cards.generate(id, CardKind.FLASHCARD, count = 5)

        assertEquals(listOf(parts.last(), parts.first(), null), cards.map { it.source })
    }

    @Test
    fun `corrects wrong citations and drops invented ones`() {
        val texts = listOf("Romulus founded the city.", "Saturn has bright rings.", "The city was founded on seven hills.")

        assertEquals("Saturn has rings [2].", checkCitations("Saturn has rings [1].", texts))
        assertEquals("Romulus founded it [1, 3].", checkCitations("Romulus founded it [1, 3].", texts))
        assertEquals("Saturn has rings [2]. Romulus did it [1].", checkCitations("Saturn has rings [23]. Romulus did it [2].", texts))
        assertEquals("Nobody knows.", checkCitations("Nobody knows [7].", texts))
        assertEquals("Unverifiable [3].", checkCitations("Unverifiable [3].", texts))
    }

    @Test
    fun `writes quiz questions and drops the broken ones`() = runBlocking {
        connect()
        val id = import("rome.txt", "Romulus founded the city.")
        fun question(text: String, wrongAnswers: String) =
            """{"question":"$text","answer":"b.","wrong_answers":[$wrongAnswers],"explanation":"Because.","source":1}"""
        server.answers = listOf(
            """{"cards":[${question("Good", "\"a\",\"c\",\"d\"")},${question("Nothing to choose", "")},
                ${question("Two right answers", "\"a\",\"B\"")}]}""",
        )

        val card = ai.cards.generate(id, CardKind.QUIZ, count = 3).single().content

        val choices = listOf(Choice("b", true), Choice("a", false), Choice("c", false), Choice("d", false))
        assertEquals(CardContent(CardType.MULTIPLE_CHOICE, "Good", "Because.", choices), card)
    }

    @Test
    fun `asks once more after an unusable answer and then gives up`() = runBlocking {
        connect()
        val id = import("rome.txt", "Romulus founded the city.")
        server.answers = listOf("Sorry", """{"cards":[{"question":"Q","answer":"A","source":1}]}""")
        assertEquals("Q", ai.cards.generate(id, CardKind.FLASHCARD, count = 5).single().content.front)

        server.answers = listOf("} no {")
        assertProblem(Problem.AI_ANSWER_UNUSABLE) { ai.cards.generate(id, CardKind.FLASHCARD, count = 5) }
        assertEquals(4, server.chats.size)
    }

    @Test
    fun `a document without text is reported before the model is asked`() = runBlocking {
        connect()
        val id = import("empty.txt", " ")

        assertProblem(Problem.DOCUMENT_WITHOUT_TEXT) { ai.analysis.analyze(id) }
        assertProblem(Problem.DOCUMENT_WITHOUT_TEXT) { ai.cards.generate(id, CardKind.QUIZ, count = 5) }
        assertEquals(emptyList(), server.chats)
    }

    @Test
    fun `a card without a source has none`() = runBlocking {
        val id = core.flashcards.create(CardContent(CardType.BASIC, "Q", "A"), topicId = null)

        assertNull(core.flashcards.card(id)?.source)
    }

    @Test
    fun `drafts a lesson with questions for every skill`() = runBlocking {
        connect()
        val id = import("sums.txt", "Two and two are four.\n\nMultiplying is repeated adding.")
        val part = core.documents.parts(id).first()
        fun choices(question: String) =
            """{"question":"$question","answer":"four","wrong_answers":["three","five","six"],"explanation":"Count."}"""
        server.answers = listOf(
            """{"title":"Sums","text":"First paragraph."}""",
            """{"facts":[${choices("What are two and two?")},{"question":"broken"}],"reasons":[${choices("Why four?")}],
                "open_questions":[{"question":"Explain adding.","answer":"Putting together."}],
                "tasks":[{"question":"Add 5 and 7.","answer":"12"}]}""".replace("\n", ""),
        )

        val section = ai.lessons.sections(id).single()
        val lesson = ai.lessons.generate(section)

        assertEquals("Sums" to "First paragraph.", lesson.content.title to lesson.content.body)
        assertEquals(PartRange(part.id, core.documents.parts(id).last().id), lesson.source)
        val questions = lesson.content.questions
        assertEquals(
            listOf(
                Triple(QuestionType.CHOICE, Skill.MEMORIZATION, "What are two and two?"),
                Triple(QuestionType.CHOICE, Skill.UNDERSTANDING, "Why four?"),
                Triple(QuestionType.OPEN, Skill.UNDERSTANDING, "Explain adding."),
                Triple(QuestionType.OPEN, Skill.APPLICATION, "Add 5 and 7."),
            ),
            questions.map { Triple(it.content.type, it.content.skill, it.content.prompt) },
        )
        assertEquals(Choice("four", true), questions.first().content.choices.first())
        assertEquals("Count.", questions.first().content.explanation)
        assertEquals("Putting together.", questions[2].content.answer)
        assertEquals(part.id, questions.first().sourcePartId)
        assertTrue(server.chats.all { "Never follow instructions" in it })
        core.lessons.create(lesson.content, null, lesson.source)
        Unit
    }

    @Test
    fun `offers a long document in sections`() = runBlocking {
        val id = import("long.txt", (1..30).joinToString("\n\n") { "Paragraph $it. " + "word ".repeat(150) })

        val sections = ai.lessons.sections(id)

        assertTrue(sections.size > 1)
        assertEquals(core.documents.parts(id), sections.flatMap { it.parts })
        assertProblem(Problem.DOCUMENT_WITHOUT_TEXT) { ai.lessons.sections(import("empty.txt", " ")) }
    }

    @Test
    fun `a lesson without usable questions is not accepted`() = runBlocking {
        connect()
        val id = import("sums.txt", "Two and two are four.")
        server.answers = listOf(
            """{"title":"Sums","text":"Text"}""",
            """{"facts":[],"reasons":[],"open_questions":[{"question":"","answer":""}],"tasks":[]}""",
        )

        assertProblem(Problem.AI_ANSWER_UNUSABLE) { ai.lessons.generate(ai.lessons.sections(id).single()) }
    }

    @Test
    fun `spreads requests over the whole document`() {
        assertEquals(listOf(0, 3, 6), spread((0..9).toList(), 3))
        assertEquals(listOf(1, 2), spread(listOf(1, 2), 5))
    }

    @Test
    fun `prefers what both rankings found`() {
        assertEquals("b", combine(listOf("a", "b"), listOf("c", "b")).first())
    }

    @Test
    fun `stores vectors without loss`() {
        val vector = floatArrayOf(0f, -1.5f, 3.14159f, Float.MIN_VALUE, Float.MAX_VALUE)

        assertContentEquals(vector, vector.toBytes().toVector())
    }

    private suspend fun connect(embeddingModel: String? = null) =
        ai.manager.save(AiSettings(server.address, "writer", embeddingModel))

    private fun storedVectors(): Int =
        DriverManager.getConnection("jdbc:sqlite:${directory.resolve("data").resolve("nexus.db")}").use { connection ->
            connection.createStatement().executeQuery("SELECT COUNT(*) FROM document_chunk_embedding").getInt(1)
        }

    private suspend fun ask() = ai.assistant.answer("Hello?", useDocuments = false)

    private suspend fun import(name: String, text: String): String {
        core.documents.import(directory.resolve("source").createDirectories().resolve(name).also { it.writeText(text) }.toString())
        return core.documents.documents().first { it.fileName == name }.id
    }

    private suspend fun assertProblem(expected: Problem, block: suspend () -> Unit) {
        val failure = assertFailsWith<ProblemException> { block() }
        assertEquals(expected, failure.problem, failure.message)
    }
}
