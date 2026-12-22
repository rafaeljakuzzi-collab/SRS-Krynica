package app.nexus.core.progress

import app.nexus.core.lessons.Skill
import kotlin.time.Duration
import kotlin.time.Instant

/** [points] of at most [total]. A partly right answer gives half a point. */
data class Share(val points: Double, val total: Int) {
    val fraction: Double get() = points / total
}

data class TopicName(val subject: String, val name: String)

/** [topic] is null for what is not filed under a topic. [skills] only has skills with answers. */
data class TopicProgress(val topic: TopicName?, val skills: Map<Skill, Share>)

data class WeakArea(val topic: TopicName?, val skill: Skill, val share: Share)

enum class Achievement { FIRST_REVIEW, FIRST_LESSON, FIRST_EXAM, SEVEN_DAYS, THIRTY_DAYS, HUNDRED_REVIEWS, THOUSAND_REVIEWS }

/** What the user's answers suggest. It is an estimate and does not prove what the user knows. */
data class LearningProgress(
    /** Points for work done, whether or not the answers were right. */
    val xp: Long,
    val streakDays: Int,
    /** Days with learning among the last 30. */
    val activeDays: Int,
    /** Time spent on cards, questions and exams. Reading a lesson is not measured. */
    val timeSpent: Duration,
    val reviews: Long,
    val answers: Long,
    /** Cards remembered after a day or longer, in the last 30 days. Null without such reviews. */
    val recalled: Share?,
    /** Answers to questions in the last 30 days. Null without answers. */
    val answeredRight: Share?,
    /** Based on the latest answer to each question and card. */
    val topics: List<TopicProgress>,
    /** The weakest first. */
    val weakAreas: List<WeakArea>,
    /** When each achievement was earned, or null. */
    val achievements: Map<Achievement, Instant?>,
)

fun interface ProgressRepository {
    /** Also stores the achievements that were earned since the last time. */
    suspend fun load(now: Instant): LearningProgress
}
