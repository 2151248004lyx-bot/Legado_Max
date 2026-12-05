package io.legado.app.ui.main.bookshelf.compose.lumi

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItem
import io.legado.app.ui.widget.components.AppBookCover
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 铅笔立体书架：木杆铅笔当层板、书是有厚度的彩色书脊，最右侧立一本封面朝前的"在读"书。
 * 交互与其它书架一致：点书走快照过场进阅读页，横向拖动按列吸附。
 */

private val PencilGap = 4.dp
private val PencilThick = 3.dp
private val DarkInk = Color(0xFF2B2118)
private val LightInk = Color(0xFFF7F2E8)
private val PaperTop = Color(0xFFF3EADB)
private val PaperSide = Color(0xFFE2D6C2)
private val RibbonColor = Color(0xFFB23A2E)

private enum class PencilColor(val body: Int, val eraser: Int) {
    Pink(0xFFEFA9A6.toInt(), 0xFFF4C7C3.toInt()),
    Yellow(0xFFE9CE84.toInt(), 0xFFF1DFA9.toInt()),
    Coral(0xFFDD8D7B.toInt(), 0xFFEBB3A4.toInt()),
    Mint(0xFFA9C8B4.toInt(), 0xFFC6DCCB.toInt()),
}

@Composable
internal fun PencilShelfContent(
    shelfItems: List<BookshelfBookItem>,
    bottomPaddingPx: Int,
    marginPx: Int,
    onScrollBackwardChange: (Boolean) -> Unit,
    onBookClick: (BookshelfBookItem) -> Unit,
    onBookLongClick: (BookshelfBookItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val offsetPx = remember { Animatable(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val rowPitch = 164.dp
        val cols = (maxWidth / 48.dp).toInt().coerceIn(5, 9)
        val colWidth = maxWidth / cols
        val spineWidth = colWidth - 4.dp
        val bookHeight = rowPitch - 26.dp
        val rows = ((maxHeight - marginPx.dp) / rowPitch).toInt().coerceIn(2, 5)
        val perPage = rows * cols
        val pages = ceil(shelfItems.size.toFloat() / perPage).toInt().coerceAtLeast(1)
        val pageWidth = maxWidth
        val totalWidth = pageWidth * pages.toFloat()
        val stepPx = with(density) { colWidth.toPx() }
        val maxOffset = with(density) { (pageWidth * (pages - 1).toFloat()).toPx() }

        val canScrollBack by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 || offsetPx.value > 1f
            }
        }
        LaunchedEffect(canScrollBack) { onScrollBackwardChange(canScrollBack) }

        fun indexOf(row: Int, page: Int, col: Int): Int =
            page * perPage + row * cols + col

        // 点书时把这本书抽出来转成封面，再交给阅读页（照云书阁那段动态）
        var pickedKey by remember { mutableStateOf<String?>(null) }
        val pick = remember { Animatable(0f) }
        val pickAndOpen: (BookshelfBookItem) -> Unit = { book ->
            scope.launch {
                pickedKey = book.key
                pick.snapTo(0f)
                pick.animateTo(1f, tween(170))
                onBookClick(book)
                kotlinx.coroutines.delay(140)
                pickedKey = null
                pick.snapTo(0f)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pages, stepPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val snapped = (offsetPx.value / stepPx).roundToInt()
                                .coerceIn(0, (maxOffset / stepPx).roundToInt()) * stepPx
                            scope.launch {
                                offsetPx.animateTo(snapped, tween(220))
                            }
                        }
                    ) { change, drag ->
                        change.consume()
                        scope.launch {
                            offsetPx.snapTo((offsetPx.value - drag).coerceIn(0f, maxOffset))
                        }
                    }
                }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = marginPx.dp,
                    bottom = (marginPx + bottomPaddingPx).dp,
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(rows) { row ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowPitch)
                            .clip(RoundedCornerShape(0.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .offset { IntOffset(-offsetPx.value.roundToInt(), 0) }
                                .width(totalWidth)
                                .height(rowPitch),
                        ) {
                            repeat(pages) { page ->
                                PencilPage(
                                    page = page,
                                    row = row,
                                    rowPitch = rowPitch,
                                    indexOf = { col -> indexOf(row, page, col) },
                                    books = shelfItems,
                                    cols = cols,
                                    pageWidth = pageWidth,
                                    bookHeight = bookHeight,
                                    spineWidth = spineWidth,
                                    plankColor = PencilColor.entries[(page + row) % PencilColor.entries.size],
                                    pickedKey = pickedKey,
                                    pickProgress = pick.value,
                                    onBookClick = pickAndOpen,
                                    onBookLongClick = onBookLongClick,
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
private fun PencilPage(
    page: Int,
    row: Int,
    rowPitch: Dp,
    indexOf: (Int) -> Int,
    books: List<BookshelfBookItem>,
    cols: Int,
    pageWidth: Dp,
    bookHeight: Dp,
    spineWidth: Dp,
    plankColor: PencilColor,
    pickedKey: String?,
    pickProgress: Float,
    onBookClick: (BookshelfBookItem) -> Unit,
    onBookLongClick: (BookshelfBookItem) -> Unit,
) {
    Box(modifier = Modifier.width(pageWidth).height(rowPitch)) {
        // 铅笔层板
        Canvas(
            modifier = Modifier
                .width(pageWidth)
                .height(15.dp)
                .align(Alignment.BottomCenter)
                .offset(y = (-12).dp)
        ) {
            drawPencil(plankColor)
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 22.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Start,
        ) {
            repeat(cols) { col ->
                val book = books.getOrNull(indexOf(col))
                if (book != null) {
                    PencilBook(
                        book = book,
                        spineWidth = spineWidth,
                        bookHeight = bookHeight,
                        onClick = { onBookClick(book) },
                        onLongClick = { onBookLongClick(book) },
                    )
                } else {
                    Box(modifier = Modifier.width(spineWidth + PencilGap))
                }
            }
        }
        if (pickedKey != null && pickProgress > 0f) {
            val pickedCol = (0 until cols).firstOrNull { col ->
                books.getOrNull(indexOf(col))?.key == pickedKey
            }
            if (pickedCol != null) {
                val book = books.getOrNull(indexOf(pickedCol)) ?: return@Box
                LiftBook(
                    book = book,
                    bookHeight = bookHeight,
                    spineWidth = spineWidth,
                    progress = pickProgress,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (pageWidth / cols.toFloat()) * pickedCol.toFloat(), y = (-22).dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PencilBook(
    book: BookshelfBookItem,
    spineWidth: Dp,
    bookHeight: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val display = book.display
    val title = SpineText.mainTitle(display.name)
    val traits = remember(book.key) { SpineTraitsProvider.traits(book.key, title) }
    val bg = Color(SpineTraitsProvider.palette[traits.colorIndex])

    val luminance = 0.2126f * bg.red + 0.7152f * bg.green + 0.0722f * bg.blue
    val ink = if (luminance > 0.62f) DarkInk else LightInk
    val height = bookHeight * (0.84f + traits.heightFraction * 0.16f)
    val units = remember(title) { SpineText.verticalUnits(title) }
    val maxUnits = (height.value / 12.5f).toInt().coerceIn(4, 12)

    val thick = PencilThick
    Box(
        modifier = Modifier
            .width(spineWidth + thick)
            .height(height + thick * 0.6f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = spineWidth.toPx()
            val h = height.toPx()
            val t = thick.toPx()
            val top = t * 0.66f
            // 侧面（纸页）
            val side = Path().apply {
                moveTo(w, top)
                lineTo(w + t, 0f)
                lineTo(w + t, h - t * 0.2f)
                lineTo(w, h + top - t * 0.2f)
                close()
            }
            drawPath(side, PaperSide)
            // 顶面（纸页）
            val topFace = Path().apply {
                moveTo(0f, top)
                lineTo(w, top)
                lineTo(w + t, 0f)
                lineTo(t, 0f)
                close()
            }
            drawPath(topFace, PaperTop)
            // 书脊正面
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF000000).copy(alpha = 0.14f).compositeOver(bg),
                        bg,
                        Color(0xFFFFFFFF).copy(alpha = 0.12f).compositeOver(bg),
                    ),
                    startX = 0f,
                    endX = w,
                ),
                topLeft = Offset(0f, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(1.5f, 1.5f),
            )
            // 顶部红丝带
            drawRect(
                color = RibbonColor,
                topLeft = Offset(w - w * 0.09f, top + 0.5f),
                size = Size(w * 0.08f, h * 0.035f),
            )
        }
        Column(
            modifier = Modifier
                .width(spineWidth)
                .height(height)
                .offset(y = thick * 0.66f)
                .padding(top = 5.dp, bottom = 4.dp, start = 1.dp, end = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                units.take(maxUnits).forEach { unit ->
                    Text(
                        text = unit,
                        color = ink,
                        fontSize = 9.sp,
                        lineHeight = 9.6.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
            AppBookCover(
                modifier = Modifier
                    .width(spineWidth * 0.62f)
                    .height(height * 0.17f)
                    .padding(bottom = 1.dp),
                name = display.name,
                author = display.author,
                coverPath = display.getDisplayCover(),
                galleryIdentity = display.getDisplayCover() ?: display.bookUrl,
                contentDescription = null,
                cornerRadius = 1.dp,
            )
        }
    }
}

@Composable
private fun LiftBook(
    book: BookshelfBookItem,
    bookHeight: Dp,
    spineWidth: Dp,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val display = book.display
    val p = progress.coerceIn(0f, 1f)
    val coverW = spineWidth * (1f + 1.2f * p)
    val coverH = bookHeight * (0.93f + 0.04f * p)
    Box(
        modifier = modifier
            .width(coverW)
            .height(coverH)
            .graphicsLayer {
                rotationY = -32f * p
                rotationX = 7f * p
                transformOrigin = TransformOrigin(0.5f, 1f)
                cameraDistance = 16f * density
            }
    ) {
        AppBookCover(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(2.dp)),
            name = display.name,
            author = display.author,
            coverPath = display.getDisplayCover(),
            galleryIdentity = display.getDisplayCover() ?: display.bookUrl,
            contentDescription = null,
            cornerRadius = 2.dp,
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val t = PencilThick.toPx() * p
            if (t > 0f) {
                drawPath(
                    Path().apply {
                        moveTo(w, 0f)
                        lineTo(w + t, 0f)
                        lineTo(w + t, size.height - t * 0.2f)
                        lineTo(w, size.height)
                        close()
                    },
                    PaperSide,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPencil(color: PencilColor) {
    val h = 9.dp.toPx()
    val w = size.width
    val body = Color(color.body)
    val eraser = Color(color.eraser)
    val tipW = 26.dp.toPx()
    val eraserW = 20.dp.toPx()
    val bodyStart = eraserW + 6.dp.toPx()

    // 落影
    drawRoundRect(
        color = Color(0x22000000),
        topLeft = Offset(2.dp.toPx(), h + 1.dp.toPx()),
        size = Size(w - 4.dp.toPx(), 4.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx()),
    )
    // 笔杆
    drawRoundRect(
        color = body,
        topLeft = Offset(bodyStart, 0f),
        size = Size(w - bodyStart - tipW, h),
        cornerRadius = CornerRadius(2.dp.toPx()),
    )
    // 笔杆高光
    drawRect(
        color = Color(0x33FFFFFF),
        topLeft = Offset(bodyStart, 1.dp.toPx()),
        size = Size(w - bodyStart - tipW, h * 0.32f),
    )
    // 笔尖（削开的木头）
    drawPath(
        Path().apply {
            moveTo(w - tipW, 0f)
            lineTo(w, h * 0.5f)
            lineTo(w - tipW, h)
            close()
        },
        Color(0xFFE8CBA6),
    )
    // 铅芯
    drawPath(
        Path().apply {
            moveTo(w - tipW * 0.42f, h * 0.5f - h * 0.14f)
            lineTo(w, h * 0.5f)
            lineTo(w - tipW * 0.42f, h * 0.5f + h * 0.14f)
            close()
        },
        Color(0xFF5B5750),
    )
    // 橡皮 + 金属箍
    drawRoundRect(
        color = eraser,
        topLeft = Offset(0f, 0f),
        size = Size(eraserW, h),
        cornerRadius = CornerRadius(3.dp.toPx()),
    )
    drawRect(
        color = Color(0xFF8E8A82),
        topLeft = Offset(eraserW, 0f),
        size = Size(6.dp.toPx(), h),
    )
    // 底边一点阴影，让层板有厚度
    drawRect(
        color = Color(0x33000000),
        topLeft = Offset(bodyStart, h * 0.86f),
        size = Size(w - bodyStart - tipW, h * 0.14f),
    )
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}
