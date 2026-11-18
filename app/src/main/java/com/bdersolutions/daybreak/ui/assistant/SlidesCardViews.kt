package com.bdersolutions.daybreak.ui.assistant

import android.content.ActivityNotFoundException
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bdersolutions.daybreak.R
import com.bdersolutions.daybreak.data.assistant.AssistantFailure
import com.bdersolutions.daybreak.data.assistant.Slides
import com.bdersolutions.daybreak.data.assistant.SlidesCard
import com.bdersolutions.daybreak.data.assistant.SlidesFiles
import com.bdersolutions.daybreak.data.assistant.SlidesResult
import com.bdersolutions.daybreak.data.haptics.HapticEvent
import com.bdersolutions.daybreak.ui.components.Button
import com.bdersolutions.daybreak.ui.components.OutlinedButton
import com.bdersolutions.daybreak.ui.haptics.LocalHaptics
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Asks the server for the .pptx of a deck. Provided by the assistant screen; without it a card cannot make its file. */
internal val LocalSlidesBuilder = compositionLocalOf<suspend (SlidesCard) -> SlidesResult> {
    { SlidesResult.Failed(AssistantFailure.UNAVAILABLE) }
}

private enum class SlidesAction { OPEN, SHARE }

/**
 * The cover of a deck as it will look in the file: the accent colour and text colour of that theme. These
 * mirror `SLIDE_THEMES` on the server (update-server/src/slides.js), because they preview the file's colours,
 * not the app's, so they are not read from [MaterialTheme].
 */
private fun coverColors(theme: String): Pair<Color, Color> = when (theme) {
    "forest" -> Color(0xFF2E7D4F) to Color(0xFFFFFFFF)
    "sunset" -> Color(0xFFD9552B) to Color(0xFFFFFFFF)
    "night" -> Color(0xFF7FA6FF) to Color(0xFF12151C)
    else -> Color(0xFF3B6FE0) to Color(0xFFFFFFFF)
}

@StringRes
private fun failureText(reason: AssistantFailure): Int = when (reason) {
    AssistantFailure.OFFLINE -> R.string.assistant_error_offline
    AssistantFailure.BUSY -> R.string.assistant_error_busy
    else -> R.string.assistant_slides_failed
}

/** A PowerPoint the assistant made: the cover, the slide titles, and Open / Share, which fetch the file on demand. */
@Composable
internal fun SlidesCardView(card: SlidesCard) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val build = LocalSlidesBuilder.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<SlidesAction?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    val chooserTitle = stringResource(R.string.assistant_slides_share_chooser)

    fun run(action: SlidesAction) {
        if (busy != null) return
        haptics.perform(HapticEvent.TAP)
        error = null
        busy = action
        scope.launch {
            val failure: Int? = when (val result = build(card)) {
                is SlidesResult.Failed -> failureText(result.reason)
                is SlidesResult.Ok -> try {
                    val file = withContext(Dispatchers.IO) { SlidesFiles.write(context, card, result.bytes) }
                    SlidesFiles.send(context, file, open = action == SlidesAction.OPEN, chooserTitle = chooserTitle)
                    null
                } catch (_: ActivityNotFoundException) {
                    R.string.assistant_slides_no_app
                } catch (_: IOException) {
                    R.string.assistant_slides_failed
                }
            }
            if (failure != null) haptics.perform(HapticEvent.ERROR)
            error = failure
            busy = null
        }
    }

    CardFrame(
        icon = Icons.Outlined.Slideshow,
        title = card.title,
        subtitle = pluralStringResource(R.plurals.assistant_slides_count, card.pageCount, card.pageCount),
    ) {
        Column(modifier = Modifier.animateContentSize(spring(dampingRatio = 0.9f, stiffness = 400f))) {
            Cover(card, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            CollapsibleRows(card.slides.withIndex().toList()) { (index, slide) -> SlideRow(number = index + 2, title = slide.title, section = slide.layout == Slides.LAYOUT_SECTION) }
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionContent(
                    primary = true,
                    busy = busy == SlidesAction.OPEN,
                    enabled = busy == null,
                    onClick = { run(SlidesAction.OPEN) },
                    label = stringResource(R.string.assistant_slides_open),
                    icon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                ActionContent(
                    primary = false,
                    busy = busy == SlidesAction.SHARE,
                    enabled = busy == null,
                    onClick = { run(SlidesAction.SHARE) },
                    label = stringResource(R.string.assistant_slides_share),
                    icon = { Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
            AnimatedVisibility(
                visible = error != null,
                enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) + fadeIn(tween(200)),
                exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = 450f)) + fadeOut(tween(120)),
            ) {
                var shown by remember { mutableStateOf(error) }
                if (error != null) shown = error
                Text(
                    text = shown?.let { stringResource(it) }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
            }
        }
    }
}

/** The title slide, drawn small in the theme's colours. */
@Composable
private fun Cover(card: SlidesCard, modifier: Modifier = Modifier) {
    val (background, foreground) = coverColors(card.theme)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .padding(20.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = foreground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            card.subtitle?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SlideRow(number: Int, title: String, section: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(24.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (section) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One of the two buttons; a spinner grows in at its start while its file is being fetched. */
@Composable
private fun ActionContent(
    primary: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: @Composable () -> Unit,
) {
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        AnimatedVisibility(
            visible = busy,
            enter = expandHorizontally(spring(dampingRatio = 0.9f, stiffness = 500f)) + fadeIn(tween(150)),
            exit = shrinkHorizontally(spring(dampingRatio = 1f, stiffness = 500f)) + fadeOut(tween(100)),
        ) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(end = 8.dp).size(16.dp))
        }
        AnimatedVisibility(visible = !busy) {
            Box(modifier = Modifier.padding(end = 8.dp)) { icon() }
        }
        Text(label)
    }
    if (primary) Button(onClick = onClick, enabled = enabled, content = content) else OutlinedButton(onClick = onClick, enabled = enabled, content = content)
}

/** The card shown while the model is still writing the deck: its name, once it has given one, and a spinner. */
@Composable
internal fun SlidesGeneratingCard(title: String?) {
    CardFrame(
        icon = Icons.Outlined.Slideshow,
        title = title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.assistant_slides_default_title),
        subtitle = stringResource(R.string.assistant_slides_generating),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.assistant_slides_generating),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
