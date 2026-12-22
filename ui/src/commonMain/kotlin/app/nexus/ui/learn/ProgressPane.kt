package app.nexus.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.core.lessons.Skill
import app.nexus.core.progress.Achievement
import app.nexus.core.progress.LearningProgress
import app.nexus.core.progress.ProgressRepository
import app.nexus.core.progress.Share
import app.nexus.core.progress.TopicProgress
import app.nexus.core.progress.WeakArea
import app.nexus.ui.assistant.ScrollingPane
import app.nexus.ui.components.LoadedContent
import app.nexus.ui.dashboard.DashboardCard
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted
import kotlin.time.Clock
import kotlin.time.Instant

@Composable
internal fun ProgressPane(repository: ProgressRepository) = ScrollingPane {
    LoadedContent(
        load = { repository.load(Clock.System.now()) },
        describeFailure = LocalStrings.current::progressFailed,
    ) { progress ->
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Activity(progress)
            DashboardCard(Modifier.fillMaxWidth()) {
                Heading(LocalStrings.current.weakAreas)
                WeakAreas(progress.weakAreas)
            }
            TopicsCard(progress.topics)
            AchievementsCard(progress.achievements)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Activity(progress: LearningProgress) {
    val strings = LocalStrings.current
    val facts = listOf(
        strings.points to "${progress.xp}",
        strings.daysInARow to "${progress.streakDays}",
        strings.activeDays to "${progress.activeDays} / 30",
        strings.timeSpent to strings.timeSpent(progress.timeSpent),
        strings.reviewsDone to "${progress.reviews}",
        strings.questionsAnswered to "${progress.answers}",
        strings.cardsRemembered to strings.percent(progress.recalled),
        strings.answersRight to strings.percent(progress.answeredRight),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 4,
    ) {
        facts.forEach { (label, value) ->
            DashboardCard(Modifier.weight(1f).widthIn(min = 120.dp)) {
                Muted(label)
                Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
    Muted(strings.last30Days)
}

/** The skills that need work, or why there are none. */
@Composable
internal fun WeakAreas(areas: List<WeakArea>) {
    val strings = LocalStrings.current
    if (areas.isEmpty()) Muted(strings.noWeakAreas)
    areas.forEach { area ->
        Column {
            Text(strings.topicName(area.topic), color = MaterialTheme.colorScheme.onSurface)
            Muted(strings.skillPoints(area.skill, area.share))
        }
    }
}

@Composable
private fun TopicsCard(topics: List<TopicProgress>) = DashboardCard(Modifier.fillMaxWidth()) {
    val strings = LocalStrings.current
    Heading(strings.byTopic)
    Muted(strings.estimateHint)
    topics.forEach { topic ->
        Text(strings.topicName(topic.topic), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
        Skill.entries.forEach { skill -> topic.skills[skill]?.let { SkillBar(skill, it) } }
    }
}

@Composable
private fun SkillBar(skill: Skill, share: Share) {
    Muted(LocalStrings.current.skillPoints(skill, share))
    LinearProgressIndicator(progress = { share.fraction.toFloat() }, modifier = Modifier.fillMaxWidth(), drawStopIndicator = {})
}

@Composable
private fun AchievementsCard(achievements: Map<Achievement, Instant?>) = DashboardCard(Modifier.fillMaxWidth()) {
    val strings = LocalStrings.current
    Heading(strings.achievements)
    achievements.forEach { (achievement, earnedAt) ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val color = MaterialTheme.colorScheme.run { if (earnedAt == null) onSurfaceVariant else onSurface }
            Text(strings.label(achievement), Modifier.weight(1f), color = color)
            Muted(earnedAt?.let { strings.ago(Clock.System.now() - it) } ?: strings.notYet)
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
}
