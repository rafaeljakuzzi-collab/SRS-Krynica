package app.nexus.core.progress

import app.nexus.core.dashboard.streak
import app.nexus.core.database.ActivityTotals
import app.nexus.core.database.NexusDatabase
import app.nexus.core.flashcards.Rating
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.Skill
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private const val RECENT_DAYS = 30

/** Someone who thinks longer about one answer has probably left the computer. */
private val LongestAnswer = 5.minutes

private const val XP_PER_REVIEW = 1
private const val XP_PER_ANSWER = 2
private const val XP_PER_LESSON = 10
private const val XP_PER_EXAM = 20

private const val ANSWERS_FOR_WEAK_AREA = 3
private const val WEAK_BELOW = 0.7
private const val MAX_WEAK_AREAS = 5

/** [dayOf] numbers the user's days, so that consecutive days have consecutive numbers. */
internal class SqlProgressRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val dayOf: (Instant) -> Long,
) : ProgressRepository {
    private val queries = database.progressQueries

    override suspend fun load(now: Instant): LearningProgress = withContext(ioDispatcher) {
        database.transactionWithResult {
            val totals = queries.activityTotals().executeAsOne()
            val today = dayOf(now)
            val days = database.dashboardQueries.learningTimes().executeAsList()
                .map { dayOf(Instant.fromEpochMilliseconds(it)) }
                .toSet()
            val since = (now - RECENT_DAYS.days).toEpochMilliseconds()
            val topics = topics()
            LearningProgress(
                xp = xp(totals),
                streakDays = streak(days, today),
                activeDays = days.count { it in today - RECENT_DAYS + 1..today },
                timeSpent = timeSpent(),
                reviews = totals.reviews,
                answers = totals.answers,
                recalled = queries.recalledCards(since, 1.days.inWholeMilliseconds).executeAsOne()
                    .let { shareOf(it.recalled.toDouble(), it.total.toInt()) },
                answeredRight = queries.answerResults(since).executeAsList()
                    .let { results -> shareOf(results.sumOf(::pointsFor), results.size) },
                topics = topics,
                weakAreas = weakAreas(topics),
                achievements = achievements(totals, longestStreak(days), now),
            )
        }
    }

    private fun timeSpent(): Duration {
        val answers = queries.reviewDurations().executeAsList() + queries.answerDurations().executeAsList()
        val exams = queries.examDurations().executeAsList().map { exam ->
            val length = (exam.ended_at - exam.started_at).milliseconds
            minOf(length, LongestAnswer * exam.answers.toInt())
        }
        return (answers.map { minOf(it.milliseconds, LongestAnswer) } + exams)
            .fold(Duration.ZERO, Duration::plus)
    }

    private fun topics(): List<TopicProgress> {
        val names = queries.topicNames().executeAsList().associate { it.id to TopicName(it.subject_name, it.name) }
        val points = queries.latestAnswers().executeAsList()
            .map { Triple(it.topic_id, Skill.valueOf(it.skill_level), pointsFor(it.result)) } +
            queries.latestRatings().executeAsList()
                .map { Triple(it.topic_id, Skill.MEMORIZATION, if (Rating.valueOf(it.rating) == Rating.AGAIN) 0.0 else 1.0) }
        return points.groupBy { it.first }
            .map { (topicId, ofTopic) ->
                val skills = ofTopic.groupBy({ it.second }, { it.third }).mapValues { (_, all) -> Share(all.sum(), all.size) }
                TopicProgress(names[topicId], skills)
            }
            .sortedWith(compareBy({ it.topic == null }, { it.topic?.subject?.lowercase() }, { it.topic?.name?.lowercase() }))
    }

    private fun achievements(totals: ActivityTotals, longestStreak: Int, now: Instant): Map<Achievement, Instant?> {
        val stored = queries.earnedAchievements().executeAsList().associate { it.code to it.earned_at }
        return Achievement.entries.associateWith { achievement ->
            val earnedAt = stored[achievement.name]
            when {
                earnedAt != null -> Instant.fromEpochMilliseconds(earnedAt)
                achievement.isEarned(totals, longestStreak) -> now.also { store(achievement, it) }
                else -> null
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun store(achievement: Achievement, now: Instant) {
        queries.insertAchievement(Uuid.random().toString(), achievement.name, now.toEpochMilliseconds())
    }
}

private fun xp(totals: ActivityTotals): Long =
    totals.reviews * XP_PER_REVIEW + totals.answers * XP_PER_ANSWER + totals.lessons * XP_PER_LESSON + totals.exams * XP_PER_EXAM

private fun Achievement.isEarned(totals: ActivityTotals, longestStreak: Int): Boolean = when (this) {
    Achievement.FIRST_REVIEW -> totals.reviews >= 1
    Achievement.FIRST_LESSON -> totals.lessons >= 1
    Achievement.FIRST_EXAM -> totals.exams >= 1
    Achievement.SEVEN_DAYS -> longestStreak >= 7
    Achievement.THIRTY_DAYS -> longestStreak >= 30
    Achievement.HUNDRED_REVIEWS -> totals.reviews >= 100
    Achievement.THOUSAND_REVIEWS -> totals.reviews >= 1_000
}

private fun weakAreas(topics: List<TopicProgress>): List<WeakArea> = topics
    .flatMap { topic -> topic.skills.map { (skill, share) -> WeakArea(topic.topic, skill, share) } }
    .filter { it.share.total >= ANSWERS_FOR_WEAK_AREA && it.share.fraction < WEAK_BELOW }
    .sortedBy { it.share.fraction }
    .take(MAX_WEAK_AREAS)

private fun shareOf(points: Double, total: Int): Share? = if (total == 0) null else Share(points, total)

private fun pointsFor(result: String): Double = AnswerResult.valueOf(result).points

internal fun longestStreak(days: Set<Long>): Int = days
    .filter { it - 1 !in days }
    .maxOfOrNull { first -> generateSequence(first) { it + 1 }.takeWhile { it in days }.count() } ?: 0
