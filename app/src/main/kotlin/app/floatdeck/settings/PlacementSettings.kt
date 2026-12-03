@file:Suppress("ktlint:standard:function-naming")

package app.floatdeck.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.floatdeck.R
import app.floatdeck.data.PlacementMargins
import app.floatdeck.data.SettingsRepository
import app.floatdeck.gl.FloatDeckRenderer
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Largest margin a slider can set: the two sides always leave room for the portraits. */
private const val MAX_MARGIN = 0.4f
private const val CARD_CORNER_FRACTION = 0.12f

/** Portrait cards per column drawn when no template is selected yet. */
private const val FALLBACK_COLUMN_SIZE = 6

/** Preview sizing: the landscape frame gets this share of the width, the rest is capped by height. */
private const val LANDSCAPE_SHARE = 0.6f
private val PREVIEW_MAX_HEIGHT = 240.dp
private val PREVIEW_SPACING = 12.dp

/** Screen state a placement preview and its controls refer to. */
private enum class PlacementScene(
    val labelRes: Int,
    val descriptionRes: Int,
) {
    Lock(R.string.placement_scene_lock, R.string.placement_lock_desc),
    Home(R.string.placement_scene_home, R.string.placement_home_desc),
}

/**
 * Portrait placement margins setting.
 *
 * A lock-screen / home-screen switch, previews of both orientations drawn to
 * the device's aspect ratio with the selected template's portraits, and one
 * slider per margin. Self-contained component: reads the current values from
 * [SettingsRepository.placementMargins] itself and writes them back when a
 * slider drag ends — no external state required. Kept in its own file so a
 * settings-page redesign can move it freely.
 *
 * @param templateId the template whose portraits the previews show; blank
 * falls back to placeholder cards
 */
@Composable
fun PlacementSettings(
    repo: SettingsRepository,
    templateId: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Held as a state object so a commit always reads the latest values.
    val margins = remember { mutableStateOf(PlacementMargins.DEFAULT) }

    LaunchedEffect(repo) {
        repo.placementMargins.collect { margins.value = it }
    }

    val portraits by produceState<TemplatePortraitModels?>(initialValue = null, key1 = templateId) {
        value = withContext(Dispatchers.IO) { templatePortraitModels(context, templateId) }
    }
    var sceneIndex by rememberSaveable { mutableIntStateOf(0) }
    val scene = PlacementScene.entries.getOrElse(sceneIndex) { PlacementScene.Lock }

    val persist: () -> Unit = { scope.launch { repo.setPlacementMargins(margins.value) } }

    Column(modifier = modifier.fillMaxWidth()) {
        SceneSelector(
            selected = scene,
            onSelect = { sceneIndex = it.ordinal },
        )
        Spacer(Modifier.height(12.dp))
        PlacementPreviews(
            scene = scene,
            portraits = portraits,
            margins = margins.value,
        )
        Description(stringResource(scene.descriptionRes))
        when (scene) {
            PlacementScene.Lock -> {
                MarginSlider(
                    labelRes = R.string.placement_margin_top,
                    value = margins.value.lockTop,
                    onChange = { margins.value = margins.value.copy(lockTop = it) },
                    onCommit = persist,
                )
                MarginSlider(
                    labelRes = R.string.placement_margin_bottom,
                    value = margins.value.lockBottom,
                    onChange = { margins.value = margins.value.copy(lockBottom = it) },
                    onCommit = persist,
                )
                MarginSlider(
                    labelRes = R.string.placement_margin_sides,
                    value = margins.value.lockSide,
                    onChange = { margins.value = margins.value.copy(lockSide = it) },
                    onCommit = persist,
                )
            }
            PlacementScene.Home -> {
                MarginSlider(
                    labelRes = R.string.placement_margin_sides,
                    value = margins.value.homeSide,
                    onChange = { margins.value = margins.value.copy(homeSide = it) },
                    onCommit = persist,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SceneSelector(
    selected: PlacementScene,
    onSelect: (PlacementScene) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.widthIn(max = 320.dp)) {
        PlacementScene.entries.forEachIndexed { index, scene ->
            SegmentedButton(
                selected = selected == scene,
                onClick = { onSelect(scene) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = PlacementScene.entries.size),
                // No leading check: it would squeeze the label and shift it on selection.
                icon = {},
            ) {
                Text(stringResource(scene.labelRes))
            }
        }
    }
}

/**
 * Two device-shaped previews of [scene]: the device held upright and on its
 * side, both at the device's real width/height ratio.
 */
@Composable
private fun PlacementPreviews(
    scene: PlacementScene,
    portraits: TemplatePortraitModels?,
    margins: PlacementMargins,
) {
    val configuration = LocalConfiguration.current
    val longSide = maxOf(configuration.screenWidthDp, configuration.screenHeightDp)
    val shortSide = minOf(configuration.screenWidthDp, configuration.screenHeightDp)
    if (longSide <= 0 || shortSide <= 0) return

    // The device's width/height ratio when held upright.
    val uprightRatio = shortSide.toFloat() / longSide
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val placeholder = remember(placeholderColor) { ColorPainter(placeholderColor) }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val landscapeWidth = (maxWidth - PREVIEW_SPACING) * LANDSCAPE_SHARE
        val landscapeHeight = landscapeWidth * uprightRatio
        val uprightWidth = minOf(PREVIEW_MAX_HEIGHT * uprightRatio, maxWidth - landscapeWidth - PREVIEW_SPACING)
        val uprightHeight = uprightWidth / uprightRatio

        Row(
            horizontalArrangement = Arrangement.spacedBy(PREVIEW_SPACING, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            PreviewFrame(
                scene = scene,
                portraits = portraits,
                margins = margins,
                width = uprightWidth,
                height = uprightHeight,
                isLandscape = false,
                labelRes = R.string.placement_preview_portrait,
                placeholder = placeholder,
            )
            PreviewFrame(
                scene = scene,
                portraits = portraits,
                margins = margins,
                width = landscapeWidth,
                height = landscapeHeight,
                isLandscape = true,
                labelRes = R.string.placement_preview_landscape,
                placeholder = placeholder,
            )
        }
    }
}

/** A screen-shaped frame with the margin guides, the portraits and a caption. */
@Composable
private fun PreviewFrame(
    scene: PlacementScene,
    portraits: TemplatePortraitModels?,
    margins: PlacementMargins,
    width: Dp,
    height: Dp,
    isLandscape: Boolean,
    labelRes: Int,
    placeholder: ColorPainter,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                Modifier
                    .size(width, height)
                    .clip(shape)
                    // The page background colour: a theme role the app actually
                    // defines, unlike the cooler Material fallbacks.
                    .background(MaterialTheme.colorScheme.surface),
        ) {
            MarginGuides(scene, margins)
            PreviewCards(scene, portraits, margins, width, height, isLandscape, placeholder)
            // Drawn last so the outline stays visible over cards touching an edge.
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            )
        }
        Text(
            stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * Dashed guides on the margin lines: a box for the lock-screen grid, two
 * lines for the home-screen columns. Drawn under the cards, so only the
 * stretches no card covers stay visible.
 */
@Composable
private fun BoxScope.MarginGuides(
    scene: PlacementScene,
    margins: PlacementMargins,
) {
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier =
            Modifier.matchParentSize().drawBehind {
                val frameWidth = size.width
                val frameHeight = size.height
                when (scene) {
                    PlacementScene.Lock -> {
                        val side = margins.lockSide.coerceIn(0f, 1f) * frameWidth
                        val top = margins.lockTop.coerceIn(0f, 1f) * frameHeight
                        val bottom = frameHeight - margins.lockBottom.coerceIn(0f, 1f) * frameHeight
                        drawRoundRect(
                            color = guideColor,
                            topLeft = Offset(minOf(side, frameWidth - side), minOf(top, bottom)),
                            size = Size((frameWidth - 2f * side).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius(3.dp.toPx()),
                            style = dashedStroke(),
                        )
                    }
                    PlacementScene.Home -> {
                        val stroke = dashedStroke()
                        val side = margins.homeSide.coerceIn(0f, 1f) * frameWidth
                        drawLine(
                            guideColor,
                            Offset(side, 0f),
                            Offset(side, frameHeight),
                            strokeWidth = stroke.width,
                            pathEffect = stroke.pathEffect,
                        )
                        drawLine(
                            guideColor,
                            Offset(frameWidth - side, 0f),
                            Offset(frameWidth - side, frameHeight),
                            strokeWidth = stroke.width,
                            pathEffect = stroke.pathEffect,
                        )
                    }
                }
            },
    )
}

/** 1dp dashed stroke for the preview's margin guides. */
private fun DrawScope.dashedStroke(): Stroke =
    Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))

/**
 * Draws the template's portraits where the wallpaper would put them on a
 * screen of this shape: the card proportions and the placement math are the
 * renderer's own functions, so the preview cannot drift from the wallpaper.
 */
@Composable
private fun BoxScope.PreviewCards(
    scene: PlacementScene,
    portraits: TemplatePortraitModels?,
    margins: PlacementMargins,
    width: Dp,
    height: Dp,
    isLandscape: Boolean,
    placeholder: ColorPainter,
) {
    val models: List<Any?> = portraits?.let { it.left + it.right } ?: List(2 * FALLBACK_COLUMN_SIZE) { null }
    val total = models.size
    if (total == 0) return

    val aspect = width / height
    val (cardWidth, cardHeight) =
        when (scene) {
            PlacementScene.Lock -> FloatDeckRenderer.lockedCardRatio(aspect)
            PlacementScene.Home -> FloatDeckRenderer.homeCardRatio(aspect)
        }
    val cardWidthDp = width * cardWidth
    val cardHeightDp = height * cardHeight
    val rows = FloatDeckRenderer.previewLockRows(total, isLandscape)
    val leftCount = FloatDeckRenderer.leftColumnCount(total)

    models.forEachIndexed { index, model ->
        val (x, y, rotation) =
            when (scene) {
                PlacementScene.Lock -> {
                    val (column, row) =
                        FloatDeckRenderer.lockedGridPosition(index, rows, margins, cardWidth, cardHeight)
                    Triple(column, row, FloatDeckRenderer.lockCardRotation(index, total))
                }
                PlacementScene.Home -> {
                    val isLeft = index < leftCount
                    val sideIndex = if (isLeft) index else index - leftCount
                    val sideCount = if (isLeft) leftCount else total - leftCount
                    val position =
                        FloatDeckRenderer.homeColumnPosition(isLeft, sideIndex, sideCount, margins.homeSide, cardWidth)
                    Triple(position[0], position[1], FloatDeckRenderer.homeColumnRotation(isLeft, sideIndex))
                }
            }
        PreviewCard(model, cardWidthDp, cardHeightDp, width * x, height * y, rotation, placeholder)
    }
}

/** One preview card: the portrait (or a placeholder), rotated about its centre like on the wallpaper. */
@Composable
private fun PreviewCard(
    model: Any?,
    width: Dp,
    height: Dp,
    centerX: Dp,
    centerY: Dp,
    rotation: Float,
    placeholder: ColorPainter,
) {
    val shape = RoundedCornerShape(width * CARD_CORNER_FRACTION)
    val modifier =
        Modifier
            .offset(x = centerX - width / 2, y = centerY - height / 2)
            .size(width, height)
            .graphicsLayer { rotationZ = rotation }
            .clip(shape)
    if (model == null) {
        Box(modifier.background(placeholder.color))
    } else {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = placeholder,
            modifier = modifier,
        )
    }
}

@Composable
private fun Description(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/**
 * One margin row: label, a 0–MAX_MARGIN slider and the current percentage.
 * [onChange] fires during the drag so the previews follow; [onCommit] once
 * the drag ends. The drag snaps to whole percents and is tracked locally, so
 * a store emission for another row never snaps a slider mid-drag.
 */
@Composable
private fun MarginSlider(
    labelRes: Int,
    value: Float,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
) {
    var pending by remember(value) { mutableFloatStateOf(value) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(labelRes),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(96.dp),
        )
        Slider(
            value = pending,
            onValueChange = {
                pending = toWholePercent(it)
                onChange(pending)
            },
            onValueChangeFinished = onCommit,
            valueRange = 0f..MAX_MARGIN,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${(pending * 100).roundToInt()}%",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            // Fixed width keeps the slider from resizing as the digits change.
            modifier =
                Modifier
                    .padding(start = 8.dp)
                    .width(44.dp),
        )
    }
}

/** Snaps a 0..1 fraction to the nearest whole percent. */
private fun toWholePercent(value: Float): Float = (value * 100).roundToInt() / 100f
