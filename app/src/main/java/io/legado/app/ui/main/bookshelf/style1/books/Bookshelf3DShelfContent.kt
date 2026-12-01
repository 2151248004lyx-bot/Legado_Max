package io.legado.app.ui.main.bookshelf.style1.books

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItem
import io.legado.app.ui.main.bookshelf.compose.lumi.BookCoverLift
import io.legado.app.ui.main.bookshelf.compose.lumi.OpenCoverHandoff
import io.legado.app.ui.widget.components.AppBookCover
import io.legado.app.ui.widget.components.loadCoverDrawable
import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// 封面朝前时的横向压缩量与剪切量：决定封面"斜着立起来"的透视感。
private const val CoverProjection = 0.66f
private const val CoverShear = -0.28f
private const val SpineShear = 0.065f

// 书与书之间的缝隙之外，中间那本抬起的高度占比。
private const val LiftFraction = 0.10f
private const val AdjacentLiftFraction = 0.25f

/** 信息条固定高度：书名 + 作者 + 翻页计数 */
private val ShelfCaptionHeight = 104.dp

/**
 * 整页 3D 立体书架：
 *
 * 一排书立在架上，中间那一本抬起来、把封面朝前翻出，两侧书脊收窄、颜色变淡；
 * 每本书按三面体绘制（书脊面 / 封面正面 / 顶面），带厚度、阴影和斜投影，
 * 书脊上的书名竖排，底部有编号与圆点。
 *
 * 尺寸按整页可用高度换算：书体高度由页面高度反推，整排书铺满页面，
 * 不是首页那种固定 300dp 的小条。左右滑动切换中间的书，松手自动吸附。
 */
@Composable
internal fun Bookshelf3DShelfContent(
    shelfItems: List<BookshelfBookItem>,
    bottomPaddingPx: Int,
    marginPx: Int,
    onScrollBackwardChange: (Boolean) -> Unit,
    onBookClick: (BookshelfBookItem) -> Unit,
    onBookLongClick: (BookshelfBookItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (shelfItems.isEmpty()) return
    val density = LocalDensity.current
    val books = shelfItems
    val bookCount = books.size

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val pageHeight = if (maxHeight.value.isFinite()) maxHeight else 600.dp
        val pageWidthPx = with(density) { maxWidth.toPx() }
        val bottomInset = with(density) { (marginPx + bottomPaddingPx).toDp() }
        val sceneHeight = (pageHeight - ShelfCaptionHeight - bottomInset).coerceAtLeast(160.dp)

        val widthLevel = AppConfig.bookshelf3dWidth
        val heightLevel = AppConfig.bookshelf3dHeight
        val spacingLevel = AppConfig.bookshelf3dSpacing
        val infoBarTop = AppConfig.bookshelf3dInfoBarTop

        val dims = remember(pageWidthPx, sceneHeight, widthLevel, heightLevel, spacingLevel) {
            ShelfDimensions(
                viewportWidth = pageWidthPx,
                sceneHeightHint = with(density) { sceneHeight.toPx() },
                widthLevel = widthLevel,
                heightLevel = heightLevel,
                spacingLevel = spacingLevel,
                density = density,
            )
        }

        val position = remember { mutableDoubleStateOf(0.0) }
        val dragStep = remember(dims) { dims.pitch * 1.8f }
        val scrollState = rememberScrollableState { delta ->
            position.doubleValue =
                (position.doubleValue + delta / dragStep)
                    .coerceIn(0.0, (bookCount - 1).toDouble())
            delta
        }
        val selectedSlot by remember(bookCount) {
            derivedStateOf {
                position.doubleValue.roundToInt().coerceIn(0, bookCount - 1)
            }
        }
        val canScrollBack = selectedSlot > 0
        LaunchedEffect(canScrollBack) {
            onScrollBackwardChange(canScrollBack)
        }

        val snapAnimation = remember {
            spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
                visibilityThreshold = 0.25f,
            )
        }
        val minimumVelocity = with(density) { 110.dp.toPx() }
        val flingBehavior = remember(dims, dragStep, bookCount, minimumVelocity) {
            ShelfFlingBehavior(position, bookCount, dragStep, minimumVelocity, snapAnimation)
        }
        val scope = rememberCoroutineScope()
        // 抽书：点中一本书后它先抬起来、朝观众抽出来，抽到位才开始翻封面。
        // 翻封面这一层只铺阅读页底色，不再画假的纸页停留，最后直接切进阅读界面。
        var openingSlot by remember { mutableStateOf<Int?>(null) }
        var openingItem by remember { mutableStateOf<BookshelfBookItem?>(null) }
        // 书架本来就在画封面，这里顺手把解码好的封面位图存下来，
        // 开书时直接交给阅读页当第一帧，省掉阅读页的二次加载和空窗
        val coverBitmaps = remember { mutableStateMapOf<String, android.graphics.Bitmap>() }
        // 场景在窗口里的位置 + 抽出来的那本书的实际矩形：转场从它继续长，不跳位
        var pendingReset by remember { mutableStateOf(false) }
        var sceneOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        var openingRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        val pull = remember { Animatable(0f) }

        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, pendingReset) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && pendingReset) {
                    pendingReset = false
                    openingItem = null
                    openingSlot = null
                    openingRect = null
                    scope.launch { pull.snapTo(0f) }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(bottom = bottomInset),
        ) {
            val scene: @Composable () -> Unit = {
                DimensionalShelfScene(
                    books = books,
                    dims = dims,
                    position = position,
                    selectedSlot = selectedSlot,
                    onOpen = { slot, book ->
                        if (openingItem == null) {
                            openingSlot = slot
                            scope.launch {
                                // 点的不是中间那本：先把那本滑到中间，再抽，动作才顺
                                val start = position.doubleValue
                                if (abs(start - slot) > 0.15) {
                                    scrollState.animateScrollBy(
                                        ((slot - start) * dragStep).toFloat(),
                                        tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                    )
                                }
                                pull.snapTo(0f)
                                // 带一点回弹的抽书：起手快、到位微微一顿再稳住，不是匀速滑出
                                pull.animateTo(
                                    1f,
                                    spring(
                                        dampingRatio = 0.70f,
                                        stiffness = 560f,
                                    ),
                                )
                                // 抽出的书最终落在哪：按抽书动画的 pivot(0.5,0.9)、1.24 倍、上移量反推
                                val left = sceneOrigin.x + dims.bookLeft(0f)
                                val w = dims.volumeWidth * 1.24f
                                val h = dims.volumeHeight * 1.24f
                                val pivotX = left + dims.volumeWidth / 2f
                                val pivotY = sceneOrigin.y + dims.seatY() + dims.volumeHeight * 0.9f
                                val top = pivotY - h * 0.9f - dims.lift * 0.55f
                                openingRect = androidx.compose.ui.geometry.Rect(
                                    pivotX - w / 2f, top, pivotX + w / 2f, top + h,
                                )
                                openingItem = book
                            }
                        }
                    },
                    pullSlot = { openingSlot },
                    pullProgress = { pull.value },
                    onCoverReady = { key, bitmap -> coverBitmaps[key] = bitmap },
                    onPreview = onBookLongClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { dims.sceneHeight.toDp() })
                        .onGloballyPositioned { sceneOrigin = it.positionInRoot() }
                        .scrollable(
                            state = scrollState,
                            orientation = Orientation.Horizontal,
                            reverseDirection = true,
                            enabled = bookCount > 1,
                            flingBehavior = flingBehavior,
                        ),
                )
            }
            val caption: @Composable () -> Unit = {
                ShelfCaption(
                    book = books.getOrNull(selectedSlot),
                    index = selectedSlot,
                    count = bookCount,
                    onStep = { step ->
                        val target = (selectedSlot + step).coerceIn(0, bookCount - 1)
                        if (target != selectedSlot) {
                            scope.launch {
                                val start = position.doubleValue
                                scrollState.animateScrollBy(
                                    ((target - start) * dragStep).toFloat(),
                                    snapAnimation,
                                )
                            }
                        }
                    },
                )
            }
            if (infoBarTop) {
                caption()
                scene()
            } else {
                scene()
                caption()
            }
        }
        // 转场的封面从"书架上那本书"的实际尺寸长起来，而不是凭空在半屏出现
        val openStartScale = remember(dims, pageWidthPx) {
            (dims.coverWidth * 1.24f / pageWidthPx).coerceIn(0.25f, 0.75f)
        }
        BookCoverLift(
            bookItem = openingItem,
            coverBitmap = openingItem?.let { coverBitmaps[it.key] },
            startScale = openStartScale,
            startRect = openingRect,
            onFinished = {
                val target = openingItem
                // 封面已铺满整屏：把这同一张图交给阅读页当第一帧，
                // 阅读页在真实正文上把它翻开——中间不再有假纸页、也不再闪
                OpenCoverHandoff.bitmap = target?.let { coverBitmaps[it.key] }
                // 关键：这里**不能**把封面清掉。阅读页冷启动期间书架窗口是冻结的，
                // 一旦先撤掉封面，就会先露出正常书架、再跳出阅读页的封面——那一下就是"卡一下"。
                // 转场状态留到回到书架（ON_RESUME）再清。
                pendingReset = true
                target?.let(onBookClick)
            },
            modifier = Modifier.fillMaxSize(),
        )
        }
    }
}

/** 书架场景：光束、投影和每本书的摆放都按像素自己算 */
@Composable
private fun DimensionalShelfScene(
    books: List<BookshelfBookItem>,
    dims: ShelfDimensions,
    position: State<Double>,
    selectedSlot: Int,
    onOpen: (Int, BookshelfBookItem) -> Unit,
    onPreview: (BookshelfBookItem) -> Unit,
    pullSlot: () -> Int? = { null },
    pullProgress: () -> Float = { 0f },
    onCoverReady: (String, android.graphics.Bitmap) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = AppConfig.isNightTheme
    val shadowTint = Color.Black.copy(alpha = if (dark) 0.62f else 0.24f)
    val beamColor = if (dark) colors.surface else Color.White

    val slots by remember(dims, books.size) {
        derivedStateOf { dims.slotsAround(position.value, books.lastIndex) }
    }

    Layout(
        modifier = modifier
            .clipToBounds()
            .drawWithCache {
                val beamCenter = Offset(
                    size.width / 2f,
                    size.height - dims.floor - dims.bodyHeight * 0.46f,
                )
                val beamRadius = dims.coverWidth * 2.1f
                val beam = Brush.radialGradient(
                    0f to beamColor.copy(alpha = if (dark) 0.10f else 0.16f),
                    0.55f to beamColor.copy(alpha = if (dark) 0.03f else 0.05f),
                    1f to Color.Transparent,
                    center = beamCenter,
                    radius = beamRadius,
                )
                val shadow = Brush.radialGradient(
                    0f to shadowTint,
                    0.42f to shadowTint.copy(alpha = shadowTint.alpha * 0.55f),
                    1f to Color.Transparent,
                    center = Offset.Zero,
                    radius = 1f,
                )
                val shadowAngle = atan2(-dims.rise.toFloat(), dims.coverRun) * 180f / PI.toFloat()
                val contactRadius = 3.5.dp.toPx()
                val liftSpread = 10.dp.toPx()
                val floorOffset = 1.dp.toPx()
                onDrawBehind {
                    val focus = position.value
                    drawCircle(beam, radius = beamRadius, center = beamCenter)
                    for (slot in slots) {
                        val distance = (slot - focus).toFloat()
                        val lift = dims.liftFraction(distance)
                        val floating = smoothStep(2f * lift / AdjacentLiftFraction)
                        val focusWeight = smoothStep(1f - abs(distance))
                        val floatingOpacity = 0.16f + 0.32f * focusWeight
                        val shadowOpacity = 1f - floating * (1f - floatingOpacity)
                        val left = dims.bookLeft(distance)
                        val centerX = left + dims.volumeWidth * 0.47f
                        val centerY = dims.seatY() + dims.volumeHeight -
                            dims.rise * 0.48f + floorOffset
                        withTransform({
                            translate(centerX, centerY)
                            rotate(shadowAngle, pivot = Offset.Zero)
                            scale(
                                dims.volumeWidth * (0.57f + 0.10f * lift),
                                contactRadius + liftSpread * lift,
                                pivot = Offset.Zero,
                            )
                        }) {
                            drawCircle(shadow, radius = 1f, center = Offset.Zero, alpha = shadowOpacity)
                        }
                    }
                }
            },
        content = {
            for (slot in slots) {
                key(slot) {
                    val book = books.getOrNull(slot)
                    if (book != null) {
                        ShelfVolume(
                            book = book,
                            number = "%02d".format(slot + 1),
                            dims = dims,
                            position = position,
                            slot = slot,
                            selectedSlot = selectedSlot,
                            withCover = abs(slot - selectedSlot) <= 2,
                            // 这里只构造 lambda：slot 是否在抽、抽到多少，都在绘制阶段读，
                            // 点击瞬间不会让整排书重组/重新测量（那是"点一下卡一下"的来源之一）
                            pull = { if (pullSlot() == slot) pullProgress() else 0f },
                            onOpen = { onOpen(slot, book) },
                            onPreview = { onPreview(book) },
                            onCoverReady = { bitmap -> onCoverReady(book.key, bitmap) },
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val volumes = measurables.map {
            it.measure(Constraints.fixed(dims.volumeWidth, dims.volumeHeight))
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            val focus = position.value
            volumes.forEachIndexed { index, volume ->
                val slot = slots.first + index
                val distance = (slot - focus).toFloat()
                val lift = dims.liftFraction(distance)
                val x = dims.bookLeft(distance)
                val y = dims.seatY() - dims.lift * lift
                volume.place(x.roundToInt(), y.roundToInt())
            }
        }
    }
}

/** 一本书：书脊面 + 封面正面 + 顶面，最后按整体轮廓裁切 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfVolume(
    book: BookshelfBookItem,
    number: String,
    dims: ShelfDimensions,
    position: State<Double>,
    slot: Int,
    selectedSlot: Int,
    withCover: Boolean,
    pull: (() -> Float)? = null,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
    onCoverReady: (android.graphics.Bitmap) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val dark = AppConfig.isNightTheme
    val density = LocalDensity.current
    val display = book.display

    val faceColor = lerp(colors.surfaceVariant, colors.surface, 0.62f)
    // 书脊染色：取这本书封面主色，再压成"染过色的纸"。取不到封面（无图/连不上/开了统一默认封面）
    // 时按书名散列挑一个固定色相——同一本书的颜色不会随重进页面而变。
    val context = LocalContext.current
    val tintKey = display.getDisplayCover() ?: display.bookUrl
    var coverTint by remember(tintKey) { mutableStateOf(coverTintCache[tintKey]) }
    LaunchedEffect(tintKey) {
        if (coverTint == null && !coverTintMiss.contains(tintKey)) {
            val drawable = if (AppConfig.useDefaultCover) {
                null
            } else {
                loadCoverDrawable(
                    context = context,
                    path = tintKey,
                    sourceOrigin = display.origin,
                    loadOnlyWifi = false,
                    requestSize = IntSize(20, 28),
                )
            }
            val sampled = drawable?.let { averageCoverColor(it) }
            if (sampled != null) {
                coverTintCache[tintKey] = sampled
            } else {
                coverTintMiss.add(tintKey)
            }
            coverTint = sampled
        }
    }
    val spineTint = remember(coverTint, tintKey, dark) {
        paperTint(coverTint ?: fallbackTint(display.name), dark)
    }
    val spineColor = lerp(faceColor, spineTint, if (dark) 0.72f else 0.84f)
    val spineBrush = remember(spineColor, colors.surface, colors.onSurface) {
        // 左缘压暗、右缘提亮，让窄窄的书脊也有一点圆柱受光的感觉
        Brush.horizontalGradient(
            listOf(
                lerp(spineColor, colors.onSurface, 0.10f),
                spineColor,
                lerp(spineColor, colors.surface, 0.34f),
            )
        )
    }
    val paperColor = if (dark) {
        lerp(faceColor, colors.onSurface, 0.18f)
    } else {
        lerp(faceColor, Color.White, 0.80f)
    }
    val ink = colors.onSurface.copy(alpha = if (dark) 0.10f else 0.13f)
    val lineColor = colors.onSurface.copy(alpha = if (dark) 0.12f else 0.10f)
    val light = if (dark) colors.onSurface else Color.White

    val outlinePath = remember(dims) { dims.outline() }
    val outlineShape = remember(outlinePath) {
        object : Shape {
            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density,
            ): Outline = Outline.Generic(outlinePath)
        }
    }

    Layout(
        modifier = Modifier
            .graphicsLayer {
                // 3D 相关属性常驻：第一帧点下去才从"2D 图层"切到"3D 图层"会多算一次
                // 离屏层，正好落在点击那一帧上，看起来就是"点一下卡一下"
                transformOrigin = TransformOrigin(0.5f, 0.9f)
                cameraDistance = 10.dp.toPx()
                val p = pull?.invoke() ?: 0f
                if (p > 0f) {
                    // 抽书：整本抬起、朝观众放大并转体，底部为轴，像真从架上抽出来
                    val s = 1f + 0.26f * p
                    scaleX = s
                    scaleY = s
                    translationY = -dims.lift * 0.60f * p
                    rotationY = -14f * p
                }
            }
            .clip(outlineShape)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onPreview,
            )
            .drawWithCache {
                val topFace = dims.topFace()
                val upperCorner = Offset(0f, dims.rise.toFloat())
                val bindingCorner = Offset(
                    dims.spineWidth.toFloat(),
                    (dims.rise + dims.spineTilt).toFloat(),
                )
                val coverTop = Offset(dims.volumeWidth.toFloat(), dims.spineTilt.toFloat())
                val bindingFoot = Offset(bindingCorner.x, dims.volumeHeight.toFloat())
                val paper = Brush.linearGradient(
                    colors = listOf(paperColor, lerp(paperColor, faceColor, 0.48f)),
                    start = upperCorner,
                    end = Offset(dims.coverRun, 0f),
                )
                val outlineStroke = Stroke(0.6.dp.toPx())
                val rimWidth = 0.9.dp.toPx()
                val separatorWidth = 0.6.dp.toPx()
                onDrawWithContent {
                    drawPath(topFace, paper)
                    drawContent()
                    drawPath(outlinePath, ink, style = outlineStroke)
                    drawLine(
                        color = lineColor,
                        start = bindingCorner,
                        end = bindingFoot,
                        strokeWidth = separatorWidth,
                    )
                    drawLine(
                        color = lineColor.copy(alpha = lineColor.alpha * 0.75f),
                        start = bindingCorner,
                        end = coverTop,
                        strokeWidth = separatorWidth,
                    )
                    val focusGlow = smoothStep(1f - abs(slot - position.value).toFloat())
                    drawLine(
                        color = light.copy(alpha = if (dark) 0.17f + focusGlow * 0.15f else 0.58f + focusGlow * 0.22f),
                        start = upperCorner,
                        end = Offset(dims.coverRun, 0f),
                        strokeWidth = rimWidth,
                    )
                    drawLine(
                        color = light.copy(alpha = if (dark) 0.10f + focusGlow * 0.13f else 0.35f + focusGlow * 0.22f),
                        start = upperCorner,
                        end = Offset(0f, (dims.rise + dims.bodyHeight).toFloat()),
                        strokeWidth = rimWidth,
                    )
                }
            },
        content = {
            // 书脊面：整体略微倾斜，竖排书名由 Canvas 逐字绘制
            Box(
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .projectFace(1f, SpineShear)
                    .background(spineBrush)
                    .drawWithCache {
                        val titleSize = (size.width * 0.52f).coerceIn(
                            9.dp.toPx(),
                            20.dp.toPx(),
                        )
                        val cellHeight = titleSize + 2.dp.toPx()
                        val availableLength = (size.height - 44.dp.toPx()).coerceAtLeast(1f)
                        val glyphs = spineGraphemes(
                            display.name,
                            (availableLength / cellHeight).toInt().coerceAtLeast(1),
                        )
                        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = colors.onSurface.copy(alpha = 0.92f).toArgb()
                            typeface = Typeface.DEFAULT
                            textAlign = Paint.Align.CENTER
                            textSize = titleSize
                        }
                        val ruleY = size.height - 20.dp.toPx()
                        val ruleInset = 2.dp.toPx()
                        val dotCenter = Offset(size.width / 2f, size.height - 8.dp.toPx())
                        val dotRadius = 2.dp.toPx()
                        val dotColor = lerp(spineTint, colors.onSurface, 0.34f).copy(alpha = 0.60f)
                        val centerX = size.width / 2f
                        val firstBaseline = (size.height - (glyphs.size - 1) * cellHeight -
                            titlePaint.ascent() - titlePaint.descent()) / 2f
                        onDrawBehind {
                            drawLine(
                                color = colors.onSurface.copy(alpha = 0.09f),
                                start = Offset(ruleInset, ruleY),
                                end = Offset(size.width - ruleInset, ruleY),
                                strokeWidth = 0.8.dp.toPx(),
                            )
                            drawCircle(dotColor, radius = dotRadius, center = dotCenter)
                            drawIntoCanvas { canvas ->
                                glyphs.forEachIndexed { index, glyph ->
                                    canvas.nativeCanvas.drawText(
                                        glyph,
                                        centerX,
                                        firstBaseline + index * cellHeight,
                                        titlePaint,
                                    )
                                }
                            }
                        }
                    },
            ) {
                Text(
                    text = number,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
                    color = colors.onSurfaceVariant.copy(alpha = 0.64f),
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
            // 封面正面：横向压扁 + 斜切，形成书块朝前立起的透视
            Box(
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .projectFace(CoverProjection, CoverShear)
                    .background(faceColor)
                    .padding(
                        horizontal = with(density) { (dims.coverWidth * 0.055f).toDp() },
                        vertical = with(density) { (dims.bodyHeight * 0.035f).toDp() },
                    ),
            ) {
                if (withCover) {
                    AppBookCover(
                        modifier = Modifier.fillMaxSize(),
                        name = display.name,
                        author = display.author,
                        coverPath = display.getDisplayCover(),
                        galleryIdentity = display.bookUrl,
                        contentDescription = display.name,
                        sourceOrigin = display.origin,
                        cornerRadius = 1.dp,
                        onDrawableReady = { drawable ->
                            (drawable as? android.graphics.drawable.BitmapDrawable)
                                ?.bitmap?.let(onCoverReady)
                        },
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(faceColor))
                }
            }
        },
    ) { measurables, constraints ->
        val spine = measurables[0].measure(Constraints.fixed(dims.spineWidth, dims.bodyHeight))
        val cover = measurables[1].measure(Constraints.fixed(dims.coverWidth, dims.bodyHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            spine.place(0, dims.rise)
            cover.place(dims.spineWidth, dims.rise + dims.spineTilt)
        }
    }
}

/** 底部信息：书名、作者、左右翻页 */
@Composable
private fun ShelfCaption(
    book: BookshelfBookItem?,
    index: Int,
    count: Int,
    onStep: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val display = book?.display
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(ShelfCaptionHeight)
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(
            text = display?.name.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = display?.author.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 4.dp)
                    .height(40.dp)
                    .background(colors.onSurface.copy(alpha = 0.035f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "\u2039",
                    modifier = Modifier.clickable { onStep(-1) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = colors.onSurfaceVariant,
                    fontSize = 18.sp,
                )
                Text(
                    text = "${index + 1} / $count",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = "\u203A",
                    modifier = Modifier.clickable { onStep(1) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = colors.onSurfaceVariant,
                    fontSize = 18.sp,
                )
            }
        }
    }
}

/** 场景尺寸：所有书本共用一套投影参数，尺寸由页面高度反推 */
private class ShelfDimensions(
    val viewportWidth: Float,
    sceneHeightHint: Float,
    widthLevel: Int,
    heightLevel: Int,
    spacingLevel: Int,
    density: Density,
) {
    val top: Float = with(density) { 8.dp.toPx() }
    val floor: Float = with(density) { 14.dp.toPx() }
    private val airLeft: Float = with(density) { 6.dp.toPx() }
    private val coverOverlap: Float = with(density) { 18.dp.toPx() }

    val coverWidth: Int
    val spineWidth: Int
    val bodyHeight: Int
    val pitch: Float
    val lift: Float
    val coverRun: Float
    val rise: Int
    val spineTilt: Int
    val pull: Float
    val volumeWidth: Int
    val volumeHeight: Int
    private val leftSpace: Float
    private val rightSpace: Float
    private val center: Float
    val leftReach: Float
    val rightReach: Float
    val sceneHeight: Float

    init {
        val available = (sceneHeightHint - top - floor).coerceAtLeast(1f)
        val widthScale = 0.90f + 0.20f * ((widthLevel.coerceIn(1, 10) - 1) / 9f)
        // 高度档位决定整排书占页面高度的比例，默认档位就接近铺满，最高档顶满整页
        val fillFraction = 0.88f + 0.12f * ((heightLevel.coerceIn(1, 10) - 1) / 9f)
        // 书体轮廓高度 ≈ 书体高 × (1 + 0.175 × widthScale)，再叠上抬起量；
        // 用这个比例反推书体高，整排书正好铺满页面高度。
        val bodyRatio = 1f + 0.175f * widthScale + LiftFraction
        val body = (available * fillFraction / bodyRatio).roundToInt().coerceAtLeast(1)
        bodyHeight = body
        coverWidth = (body / 1.60f * widthScale).roundToInt().coerceAtLeast(1)
        val spineRaw = (coverWidth * 0.135f).coerceAtLeast(with(density) { 12.dp.toPx() })
        spineWidth = spineRaw.roundToInt().coerceAtLeast(1)
        val gap = with(density) { (9.dp + (spacingLevel.coerceIn(1, 10) - 1).dp).toPx() }
        pitch = (spineWidth + gap).coerceAtLeast(1f)
        lift = body * LiftFraction
        coverRun = coverWidth * CoverProjection
        rise = (coverWidth * -CoverShear).roundToInt()
        spineTilt = (spineWidth * SpineShear).roundToInt()
        pull = coverRun * 0.37f
        volumeWidth = (spineWidth + coverRun).roundToInt()
        volumeHeight = rise + spineTilt + bodyHeight
        leftSpace = (airLeft + pull + spineWidth - pitch).coerceAtLeast(pitch * 0.34f)
        rightSpace = (spineWidth + coverRun - coverOverlap - pitch - pull)
            .coerceAtLeast(pitch * 0.34f)
        center = (viewportWidth - volumeWidth) / 2f + pull
        leftReach = ((center - leftSpace + volumeWidth) / pitch).coerceAtLeast(0f)
        rightReach = ((viewportWidth - center - rightSpace) / pitch).coerceAtLeast(0f)
        sceneHeight = volumeHeight + top + lift + floor
    }

    fun seatY(): Float = top + lift

    fun liftFraction(distance: Float): Float {
        val fromFocus = abs(distance)
        val focused = smoothStep((0.88f - fromFocus) / 0.88f)
        val adjacent = smoothStep(1f - abs(fromFocus - 1f)) * AdjacentLiftFraction
        return focused + adjacent
    }

    fun bookLeft(distance: Float): Float {
        val fromFocus = abs(distance)
        val spread = (if (distance < 0f) -leftSpace else rightSpace) * smoothStep(fromFocus)
        val pullWeight = smoothStep((1f - fromFocus) / 0.88f)
        return center + distance * pitch + spread - pull * pullWeight
    }

    fun slotsAround(focus: Double, lastSlot: Int): IntRange {
        val first = floor(focus - leftReach).toInt() - 1
        val last = ceil(focus + rightReach).toInt() + 1
        return first.coerceIn(0, lastSlot)..last.coerceIn(0, lastSlot)
    }

    fun topFace(): Path = Path().apply {
        moveTo(0f, rise.toFloat())
        lineTo(coverRun, 0f)
        lineTo(volumeWidth.toFloat(), spineTilt.toFloat())
        lineTo(spineWidth.toFloat(), (rise + spineTilt).toFloat())
        close()
    }

    fun outline(): Path = Path().apply {
        moveTo(0f, rise.toFloat())
        lineTo(coverRun, 0f)
        lineTo(volumeWidth.toFloat(), spineTilt.toFloat())
        lineTo(volumeWidth.toFloat(), (bodyHeight + spineTilt).toFloat())
        lineTo(spineWidth.toFloat(), volumeHeight.toFloat())
        lineTo(0f, (rise + bodyHeight).toFloat())
        close()
    }
}

/** 书脊染色的内存缓存：同一本书只取一次封面、只算一次平均色 */
private val coverTintCache = HashMap<String, Color>()
private val coverTintMiss = HashSet<String>()

/** 没有可用封面时的兜底色：按书名散列取固定色相，保证颜色稳定 */
private fun fallbackTint(seed: String): Color {
    val hues = floatArrayOf(12f, 36f, 54f, 162f, 192f, 214f, 264f, 328f)
    val index = (seed.hashCode() and 0x7fffffff) % hues.size
    return Color.hsv(hues[index], 0.34f, 0.72f)
}

/** 把任意色压成"染过色的纸"：留色相、降饱和、把明度拉进书脊可读的范围 */
private fun paperTint(color: Color, dark: Boolean): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    val saturation = (hsv[1] * 0.85f).coerceIn(0.14f, 0.52f)
    val value = if (dark) {
        (hsv[2] * 0.32f + 0.15f).coerceIn(0.15f, 0.40f)
    } else {
        (hsv[2] * 0.40f + 0.47f).coerceIn(0.54f, 0.93f)
    }
    return Color.hsv(hsv[0], saturation, value)
}

/** 封面缩成 20×28 再算平均色，跳过透明与近黑/近白像素，避免书脊发灰发脏 */
private fun averageCoverColor(drawable: Drawable): Color? {
    val width = 20
    val height = 28
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(AndroidCanvas(bitmap))
    var red = 0.0
    var green = 0.0
    var blue = 0.0
    var count = 0
    for (y in 0 until height) {
        for (x in 0 until width) {
            val pixel = bitmap.getPixel(x, y)
            if (AndroidColor.alpha(pixel) < 200) continue
            val r = AndroidColor.red(pixel)
            val g = AndroidColor.green(pixel)
            val b = AndroidColor.blue(pixel)
            val brightness = (r + g + b) / 3
            if (brightness < 26 || brightness > 236) continue
            red += r
            green += g
            blue += b
            count++
        }
    }
    bitmap.recycle()
    if (count == 0) return null
    return Color(
        red = (red / count / 255.0).toFloat(),
        green = (green / count / 255.0).toFloat(),
        blue = (blue / count / 255.0).toFloat(),
    )
}

private fun smoothStep(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun spineGraphemes(title: String, limit: Int): List<String> {
    val text = title.trim().replace(Regex("\\s+"), " ")
    if (text.isEmpty() || limit <= 0) return emptyList()
    val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
    val out = ArrayList<String>(limit)
    var start = breaks.first()
    var index = 0
    while (index < limit) {
        val end = breaks.next()
        if (end == BreakIterator.DONE) break
        out.add(if (limit > 1 && index == limit - 1 && end < text.length) "…" else text.substring(start, end))
        start = end
        index++
    }
    return out
}

/** 正面投影：先按 scale 横向压缩，再按 shear 斜切，形成书块的透视 */
private fun Modifier.projectFace(scale: Float, shear: Float) = drawWithCache {
    val projection = Matrix().apply {
        this[0, 0] = scale
        this[0, 1] = shear
    }
    onDrawWithContent {
        withTransform({ transform(projection) }) { this@onDrawWithContent.drawContent() }
    }
}

private fun nearestSlot(position: Double, count: Int): Int =
    position.roundToInt().coerceIn(0, count - 1)

/** 甩动：先带一点惯性，再吸附到最近一本；手感参数与参考实现一致 */
private class ShelfFlingBehavior(
    private val position: State<Double>,
    private val bookCount: Int,
    private val dragStep: Float,
    private val minimumVelocity: Float,
    private val snapAnimation: AnimationSpec<Float>,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val start = position.value
        val speed = abs(initialVelocity)
        val travelLimit = dragStep * 4f
        val carry = if (speed >= minimumVelocity) {
            (initialVelocity * 0.24f).coerceIn(-travelLimit, travelLimit)
        } else {
            0f
        }
        val target = nearestSlot(start + carry.toDouble() / dragStep, bookCount)
        val travel = ((target - start) * dragStep).toFloat()
        if (abs(travel) < 0.001f) return 0f

        val animation = if (carry * travel > 0f) {
            val duration = (abs(travel) * 2650f / speed).roundToInt().coerceIn(260, 460)
            val slope = (speed * (duration / 1000f) / abs(travel)).coerceIn(1.5f, 3f)
            tween(durationMillis = duration, easing = Easing { t ->
                t * (slope + t * (3f - 2f * slope + t * (slope - 2f)))
            })
        } else {
            snapAnimation
        }

        var remainingVelocity = 0f
        AnimationState(initialValue = 0f).animateTo(travel, animation) {
            val delta = (value + (start - position.value) * dragStep).toFloat()
            val consumed = this@performFling.scrollBy(delta)
            if (abs(delta - consumed) > 0.5f) {
                remainingVelocity = velocity
                cancelAnimation()
            }
        }
        return remainingVelocity
    }
}
