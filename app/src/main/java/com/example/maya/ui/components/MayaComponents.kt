package com.example.maya.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.maya.data.MayaEmotion
import com.example.maya.util.DeviceControlHelper
import com.example.ui.theme.EmotionCalm
import com.example.ui.theme.EmotionCurious
import com.example.ui.theme.EmotionExcited
import com.example.ui.theme.EmotionHappy
import com.example.ui.theme.EmotionSad
import com.example.ui.theme.EmotionSerious
import com.example.ui.theme.JetBrainsMonoFontFamily

fun emotionAccentColor(emotion: MayaEmotion): Color = when (emotion) {
    MayaEmotion.HAPPY -> EmotionHappy
    MayaEmotion.CALM -> EmotionCalm
    MayaEmotion.CURIOUS -> EmotionCurious
    MayaEmotion.EXCITED -> EmotionExcited
    MayaEmotion.SERIOUS -> EmotionSerious
    MayaEmotion.SAD -> EmotionSad
}

fun emotionIcon(emotion: MayaEmotion): ImageVector = when (emotion) {
    MayaEmotion.HAPPY -> Icons.Rounded.SentimentSatisfiedAlt
    MayaEmotion.CALM -> Icons.Rounded.Spa
    MayaEmotion.CURIOUS -> Icons.Rounded.Lightbulb
    MayaEmotion.EXCITED -> Icons.Rounded.AutoAwesome
    MayaEmotion.SERIOUS -> Icons.Rounded.Psychology
    MayaEmotion.SAD -> Icons.Rounded.SentimentDissatisfied
}

@Composable
fun MayaAvatar(
    size: Dp = 44.dp,
    borderColor: Color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f),
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_maya_avatar)
    } else {
        null
    }

    AsyncImage(
        model = R.drawable.img_maya_avatar,
        contentDescription = "Maya companion avatar",
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(width = 2.dp, color = borderColor, shape = CircleShape)
    )
}

@Composable
fun EmotionPill(
    emotion: MayaEmotion,
    score: Int,
    modifier: Modifier = Modifier
) {
    val accent = emotionAccentColor(emotion)
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        label = "emotion_score_progress"
    )
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = emotionIcon(emotion),
                contentDescription = emotion.label,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "${emotion.label} · $score",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Spacer(modifier = Modifier.width(6.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = accent,
                trackColor = accent.copy(alpha = 0.2f),
                modifier = Modifier
                    .width(28.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        }
    }
}

sealed class TextSegment {
    data class Plain(val text: String) : TextSegment()
    data class CodeBlock(val language: String, val code: String) : TextSegment()
}

private val CODE_FENCE_REGEX = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")

fun parseMarkdownSegments(raw: String): List<TextSegment> {
    val segments = mutableListOf<TextSegment>()
    var cursor = 0
    CODE_FENCE_REGEX.findAll(raw).forEach { match ->
        if (match.range.first > cursor) {
            val plain = raw.substring(cursor, match.range.first).trim()
            if (plain.isNotEmpty()) segments.add(TextSegment.Plain(plain))
        }
        val lang = match.groupValues[1].trim().ifEmpty { "code" }
        val code = match.groupValues[2].trimEnd()
        if (code.isNotEmpty()) segments.add(TextSegment.CodeBlock(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) segments.add(TextSegment.Plain(tail))
    }
    if (segments.isEmpty() && raw.isNotBlank()) {
        segments.add(TextSegment.Plain(raw.trim()))
    }
    return segments
}

@Composable
fun FormattedAiText(
    text: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    onCopied: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val segments = parseMarkdownSegments(text)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        segments.forEach { segment ->
            when (segment) {
                is TextSegment.Plain -> {
                    Text(
                        text = segment.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }

                is TextSegment.CodeBlock -> {
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(start = 12.dp, end = 4.dp)
                            ) {
                                Text(
                                    text = segment.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f)
                                )
                                IconButton(
                                    onClick = {
                                        DeviceControlHelper.copyToClipboard(
                                            context,
                                            "Maya Code",
                                            segment.code
                                        )
                                        onCopied("Code copied")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = segment.code,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.inverseOnSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmotionMetricBar(
    emotion: MayaEmotion,
    score: Int,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val accent = emotionAccentColor(emotion)
    val animated by animateFloatAsState(
        targetValue = score.coerceIn(0, 100) / 100f,
        label = "metric_emotion"
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = emotionIcon(emotion),
                        contentDescription = emotion.label,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${emotion.label} · ${emotion.bengaliHint}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$score%",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.SansSerif),
                    color = accent
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { animated },
                color = accent,
                trackColor = accent.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        }
    }
}

@Composable
fun MayaSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
