package app.nexus.core.flashcards

import app.cash.sqldelight.db.QueryResult
import app.nexus.core.ProblemException
import app.nexus.core.database.Flashcard as FlashcardRow
import app.nexus.core.database.NexusDatabase
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Cards in learning come back after minutes. They are shown early rather than making the user wait. */
private val LearnAhead = 20.minutes

@OptIn(ExperimentalUuidApi::class)
internal class SqlFlashcardRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val scheduler: ReviewScheduler,
    private val images: CardImages?,
) : FlashcardRepository {
    private val queries = database.flashcardsQueries

    override val canAddImages: Boolean get() = images != null

    override suspend fun cards(topicId: String?): List<FlashcardSummary> = read {
        queries.liveCards(topicId).executeAsList().map {
            FlashcardSummary(
                id = it.id,
                topicId = it.topic_id,
                type = CardType.valueOf(it.card_type),
                front = it.front,
                isSuspended = it.is_suspended != 0L,
                dueAt = dueAt(it.id, it.due_at),
            )
        }
    }

    override suspend fun card(id: String): Flashcard? = read {
        queries.liveCard(id).executeAsOneOrNull()?.let(::toCard)
    }

    override suspend fun create(
        content: CardContent,
        topicId: String?,
        alsoReversed: Boolean,
        sourcePartId: String?,
    ): String {
        requireValid(content)
        require(!alsoReversed || content.type == CardType.BASIC) { "Only basic cards can be reversed." }
        return withContext(ioDispatcher) {
            val storedImage = content.imagePath?.let { requireImages().store(it) }
            removingOnFailure(storedImage) {
                database.transactionWithResult {
                    val now = clock.now().toEpochMilliseconds()
                    if (alsoReversed) {
                        insert(content.copy(front = content.back, back = content.front), topicId, null, sourcePartId, now)
                    }
                    insert(content, topicId, storedImage, sourcePartId, now)
                }
            }
        }
    }

    override suspend fun update(id: String, content: CardContent) {
        requireValid(content)
        withContext(ioDispatcher) {
            val oldImage = liveRow(id).image_path
            val keepsImage = oldImage != null && content.imagePath == images?.absolutePath(oldImage)
            val newImage = if (keepsImage) null else content.imagePath?.let { requireImages().store(it) }
            removingOnFailure(newImage) {
                database.transaction {
                    val now = clock.now().toEpochMilliseconds()
                    val image = if (keepsImage) oldImage else newImage
                    queries.updateCard(content.type.name, content.front, content.back, image, now, id).requireChanged(id)
                    if (content.choices != choicesOf(id)) {
                        queries.deleteChoices(now, id)
                        insertChoices(id, content.choices, now)
                    }
                }
            }
            if (!keepsImage && oldImage != null) images?.delete(oldImage)
        }
    }

    override suspend fun move(id: String, topicId: String?) = write { now ->
        queries.moveCard(topicId, now, id).requireChanged(id)
    }

    override suspend fun setSuspended(id: String, suspended: Boolean) = write { now ->
        queries.suspendCard(if (suspended) 1 else 0, now, id).requireChanged(id)
    }

    override suspend fun setDue(id: String, dueAt: Instant) = write { now ->
        queries.setCardDue(dueAt.toEpochMilliseconds(), now, id).requireChanged(id)
    }

    override suspend fun delete(id: String) = withContext(ioDispatcher) {
        val image = liveRow(id).image_path
        queries.deleteCard(clock.now().toEpochMilliseconds(), id).requireChanged(id)
        if (image != null) images?.delete(image)
        Unit
    }

    override suspend fun session(now: Instant): StudySession = read {
        val nowMs = now.toEpochMilliseconds()
        val cardId = queries.firstDueCard(nowMs).executeAsOneOrNull()
            ?: queries.firstCardInLearning((now + LearnAhead).toEpochMilliseconds()).executeAsOneOrNull()
        val due = queries.dueState(nowMs).executeAsOne()
        StudySession(
            card = cardId?.let { id ->
                val card = toCard(liveRow(id))
                StudyCard(card, Rating.entries.associateWith { scheduler.schedule(card.memory, it, now).dueAt })
            },
            dueCount = due.due_count,
            nextDueAt = due.next_due_at?.let(Instant::fromEpochMilliseconds),
        )
    }

    override suspend fun answer(id: String, rating: Rating, now: Instant, duration: Duration) = write { writtenAt ->
        val next = scheduler.schedule(memoryOf(liveRow(id)), rating, now)
        val dueAt = next.dueAt.toEpochMilliseconds()
        val reviewedAt = now.toEpochMilliseconds()
        queries.scheduleCard(
            state = next.memory.state.name,
            step = next.memory.step?.toLong(),
            stability = next.memory.stability,
            difficulty = next.memory.difficulty,
            dueAt = dueAt,
            reviewedAt = reviewedAt,
            now = writtenAt,
            id = id,
        )
        queries.insertReview(
            id = newId(),
            cardId = id,
            rating = rating.name,
            reviewedAt = reviewedAt,
            durationMs = duration.inWholeMilliseconds,
            stability = next.memory.stability,
            difficulty = next.memory.difficulty,
            dueAt = dueAt,
            now = writtenAt,
        )
        Unit
    }

    override suspend fun reviews(cardId: String): List<CardReview> = read {
        queries.cardReviews(cardId).executeAsList().map {
            CardReview(
                rating = Rating.valueOf(it.rating),
                reviewedAt = Instant.fromEpochMilliseconds(it.reviewed_at),
                duration = it.duration_ms?.milliseconds,
                dueAfter = it.due_at_after?.let(Instant::fromEpochMilliseconds),
            )
        }
    }

    private fun insert(
        content: CardContent,
        topicId: String?,
        storedImage: String?,
        sourcePartId: String?,
        now: Long,
    ): String {
        val id = newId()
        queries.insertCard(id, topicId, content.type.name, content.front, content.back, storedImage, sourcePartId, now)
        insertChoices(id, content.choices, now)
        return id
    }

    private fun insertChoices(cardId: String, choices: List<Choice>, now: Long) {
        choices.forEachIndexed { position, choice ->
            queries.insertChoice(newId(), cardId, position.toLong(), choice.text, if (choice.isCorrect) 1 else 0, now)
        }
    }

    private fun choicesOf(cardId: String): List<Choice> =
        queries.liveChoices(cardId).executeAsList().map { Choice(it.text, it.is_correct != 0L) }

    private fun liveRow(id: String): FlashcardRow =
        queries.liveCard(id).executeAsOneOrNull() ?: throw NoSuchElementException(missing(id))

    private fun toCard(row: FlashcardRow) = Flashcard(
        id = row.id,
        topicId = row.topic_id,
        content = CardContent(
            type = CardType.valueOf(row.card_type),
            front = row.front,
            back = row.back,
            choices = choicesOf(row.id),
            imagePath = row.image_path?.let { images?.absolutePath(it) },
        ),
        memory = memoryOf(row),
        dueAt = dueAt(row.id, row.due_at),
        isSuspended = row.is_suspended != 0L,
        source = row.source_chunk_id?.let { queries.cardSource(it).executeAsOneOrNull() }
            ?.let { CardSource(it.title, it.page_number) },
    )

    private fun memoryOf(row: FlashcardRow) = CardMemory(
        state = CardState.valueOf(row.state),
        step = row.step?.toInt(),
        stability = row.stability,
        difficulty = row.difficulty,
        lastReviewedAt = row.last_reviewed_at?.let(Instant::fromEpochMilliseconds),
    )

    private fun dueAt(id: String, value: Long?): Instant =
        Instant.fromEpochMilliseconds(checkNotNull(value) { "Card $id has no due date." })

    private fun requireValid(content: CardContent) {
        content.problem()?.let { throw ProblemException(it) }
    }

    private inline fun <T> removingOnFailure(storedImage: String?, block: () -> T): T = try {
        block()
    } catch (failure: Exception) {
        if (storedImage != null) images?.delete(storedImage)
        throw failure
    }

    private fun requireImages(): CardImages = checkNotNull(images) { "Images are not available on this device." }

    private suspend fun <T> read(block: () -> T): T =
        withContext(ioDispatcher) { database.transactionWithResult { block() } }

    private suspend fun <T> write(block: (now: Long) -> T): T =
        withContext(ioDispatcher) { database.transactionWithResult { block(clock.now().toEpochMilliseconds()) } }

    private fun newId(): String = Uuid.random().toString()

    private fun QueryResult<Long>.requireChanged(id: String) {
        if (value == 0L) throw NoSuchElementException(missing(id))
    }

    private fun missing(id: String) = "Card $id no longer exists."
}
