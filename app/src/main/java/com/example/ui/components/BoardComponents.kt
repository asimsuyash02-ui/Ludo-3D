package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BoardPalette
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compact Ludo King-style turn bar directly below the board:
 * Left: active player's colored pawn dot + Name + brief turn status.
 * Right: smaller dice enclosed in a box whose glowing border line decreases with the turn timer.
 */
@Composable
fun TurnDiceSection(
    playerName: String,
    accentColor: Color,
    statusText: String,
    diceValue: Int,
    rolling: Boolean,
    canRoll: Boolean,
    timerActive: Boolean,
    timerProgress: Float, // 1f = full time, 0f = expired
    remainingSeconds: Int,
    palette: BoardPalette,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clampedProgress = timerProgress.coerceIn(0f, 1f)
    val timerColor = when {
        !timerActive -> accentColor.copy(alpha = 0.55f)
        clampedProgress > 0.5f -> Color(0xFF00C853)
        clampedProgress > 0.25f -> Color(0xFFFFB300)
        else -> Color(0xFFFF3D00)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.sectionBg,
        border = BorderStroke(1.5.dp, palette.sectionBorder),
        shadowElevation = if (palette.isDark) 0.dp else 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            // Left: Player dot + name (balanced weight keeps Dice dead-center!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = playerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.sectionText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Center: Compact Dice dead-center inside decreasing timer-line box
            TimerDiceBox(
                value = diceValue,
                rolling = rolling,
                enabled = canRoll,
                accentColor = accentColor,
                timerActive = timerActive,
                timerProgress = clampedProgress,
                timerColor = timerColor,
                palette = palette,
                diceSize = 48.dp,
                onRoll = onRoll,
            )

            // Right: Timer pill + brief status (balanced weight mirrors left side!)
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            ) {
                if (timerActive) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = timerColor.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = "${ceil(remainingSeconds.toFloat()).toInt().coerceAtLeast(0)}s",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = timerColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.sectionSubtext,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun TimerDiceBox(
    value: Int,
    rolling: Boolean,
    enabled: Boolean,
    accentColor: Color,
    timerActive: Boolean,
    timerProgress: Float,
    timerColor: Color,
    palette: BoardPalette,
    diceSize: Dp,
    onRoll: () -> Unit,
) {
    val boxSize = diceSize + 18.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(boxSize)
            .testTag("roll_dice_button")
            .clickable(
                enabled = enabled && !rolling,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = boxSize * 0.6f),
                onClick = onRoll,
            ),
    ) {
        // Rounded box track + decreasing perimeter countdown line
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 4.dp.toPx()
            val inset = strokeW / 2f
            val cornerPx = 16.dp.toPx()
            val rectSize = Size(size.width - strokeW, size.height - strokeW)

            // Subtle track background fill
            drawRoundRect(
                color = if (palette.isDark) Color(0xFF1A1A1E) else Color(0xFFF1F4F8),
                topLeft = Offset(inset, inset),
                size = rectSize,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
            )
            // Dim full perimeter track
            drawRoundRect(
                color = if (palette.isDark) Color(0xFF33333B) else Color(0xFFD2DAE3),
                topLeft = Offset(inset, inset),
                size = rectSize,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = strokeW),
            )

            // Active decreasing timer border line starting from top-center clockwise
            val sweepFraction = if (timerActive) timerProgress else 1f
            if (sweepFraction > 0.005f) {
                val roundPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(Offset(inset, inset), rectSize),
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                        )
                    )
                }
                val pm = PathMeasure()
                pm.setPath(roundPath, false)
                val totalLen = pm.length
                val drawLen = totalLen * sweepFraction
                val segment = Path()
                pm.getSegment(0f, drawLen, segment, true)
                drawPath(
                    path = segment,
                    color = if (timerActive) timerColor else accentColor.copy(alpha = if (enabled) 0.85f else 0.35f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }
        }

        AnimatedDiceFace(
            value = value,
            rolling = rolling,
            enabled = enabled,
            accentColor = accentColor,
            palette = palette,
            size = diceSize,
        )
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

private fun rotateVec3(v: Vec3, rx: Float, ry: Float, rz: Float): Vec3 {
    val cx = cos(rx); val sx = sin(rx)
    val cy = cos(ry); val sy = sin(ry)
    val cz = cos(rz); val sz = sin(rz)
    // X axis
    val y1 = v.y * cx - v.z * sx
    val z1 = v.y * sx + v.z * cx
    // Y axis
    val x2 = v.x * cy + z1 * sy
    val z2 = -v.x * sy + z1 * cy
    // Z axis
    val x3 = x2 * cz - y1 * sz
    val y3 = x2 * sz + y1 * cz
    return Vec3(x3, y3, z2)
}

private fun dot3(a: Vec3, b: Vec3): Float = a.x * b.x + a.y * b.y + a.z * b.z

private fun norm3(v: Vec3): Vec3 {
    val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(0.0001f)
    return Vec3(v.x / len, v.y / len, v.z / len)
}

private data class CubeFaceDef(
    val faceValue: Int,
    val corners: List<Vec3>, // CCW order facing outward
    val normal: Vec3,
)

// Standard casino die: opposite faces sum to 7 (1-6, 2-5, 3-4)
private val DICE_CUBE_FACES = listOf(
    CubeFaceDef(1, listOf(Vec3(-1f, -1f, 1f), Vec3(1f, -1f, 1f), Vec3(1f, 1f, 1f), Vec3(-1f, 1f, 1f)), Vec3(0f, 0f, 1f)),
    CubeFaceDef(6, listOf(Vec3(1f, -1f, -1f), Vec3(-1f, -1f, -1f), Vec3(-1f, 1f, -1f), Vec3(1f, 1f, -1f)), Vec3(0f, 0f, -1f)),
    CubeFaceDef(2, listOf(Vec3(1f, -1f, 1f), Vec3(1f, -1f, -1f), Vec3(1f, 1f, -1f), Vec3(1f, 1f, 1f)), Vec3(1f, 0f, 0f)),
    CubeFaceDef(5, listOf(Vec3(-1f, -1f, -1f), Vec3(-1f, -1f, 1f), Vec3(-1f, 1f, 1f), Vec3(-1f, 1f, -1f)), Vec3(-1f, 0f, 0f)),
    CubeFaceDef(3, listOf(Vec3(-1f, -1f, -1f), Vec3(1f, -1f, -1f), Vec3(1f, -1f, 1f), Vec3(-1f, -1f, 1f)), Vec3(0f, -1f, 0f)),
    CubeFaceDef(4, listOf(Vec3(-1f, 1f, 1f), Vec3(1f, 1f, 1f), Vec3(1f, 1f, -1f), Vec3(-1f, 1f, -1f)), Vec3(0f, 1f, 0f)),
)

private fun normalizedPipPositions(face: Int): List<Pair<Float, Float>> {
    val o = 0.50f
    return when (face) {
        1 -> listOf(0f to 0f)
        2 -> listOf(-o to -o, o to o)
        3 -> listOf(-o to -o, 0f to 0f, o to o)
        4 -> listOf(-o to -o, o to -o, -o to o, o to o)
        5 -> listOf(-o to -o, o to -o, 0f to 0f, -o to o, o to o)
        else -> listOf(-o to -o, o to -o, -o to 0f, o to 0f, -o to o, o to o)
    }
}

private fun blendColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = 1f,
    )
}

@Composable
fun AnimatedDiceFace(
    value: Int,
    rolling: Boolean,
    enabled: Boolean,
    accentColor: Color,
    palette: BoardPalette,
    size: Dp = 48.dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "solid_3d_dice")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    // Continuous multi-axis tumbling angles for a solid 3D cube (never flattens like paper!)
    val angleX by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angleX",
    )
    val angleY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(470, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angleY",
    )
    val angleZ by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(810, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angleZ",
    )
    val bounceArc by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(230, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bounceArc",
    )
    val settleScale by animateFloatAsState(
        targetValue = if (rolling) 1.08f else if (value == 6 && !enabled) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 380f),
        label = "settle",
    )

    val shownValue = value.coerceIn(1, 6)
    val displayScale = if (rolling) settleScale else if (enabled) pulse else 1f

    if (rolling) {
        // TRUE SOLID 3D CUBE RENDERER (zero paper-thin flipping!)
        val lightDir = remember { norm3(Vec3(-0.35f, -0.65f, 0.78f)) }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = displayScale
                    scaleY = displayScale
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f - bounceArc * this.size.height * 0.14f
                val cubeHalf = this.size.minDimension * 0.285f
                val camDist = 4.6f

                // Soft ground contact shadow that responds to height
                val shScale = 1f - bounceArc * 0.30f
                drawOval(
                    color = Color.Black.copy(alpha = 0.24f - bounceArc * 0.10f),
                    topLeft = Offset(cx - cubeHalf * 1.15f * shScale, this.size.height * 0.78f),
                    size = Size(cubeHalf * 2.30f * shScale, this.size.height * 0.16f * shScale),
                )

                fun project(v: Vec3): Offset {
                    val factor = camDist / (camDist - v.z)
                    return Offset(cx + v.x * cubeHalf * factor, cy + v.y * cubeHalf * factor)
                }

                // Transform faces, cull backfaces, sort back-to-front
                val visibleFaces = DICE_CUBE_FACES.mapNotNull { face ->
                    val rotNormal = rotateVec3(face.normal, angleX, angleY, angleZ)
                    if (rotNormal.z <= -0.02f) return@mapNotNull null
                    val rotCorners = face.corners.map { rotateVec3(it, angleX, angleY, angleZ) }
                    val avgZ = rotCorners.sumOf { it.z.toDouble() }.toFloat() / 4f
                    Triple(face, rotCorners, rotNormal to avgZ)
                }.sortedBy { it.third.second }

                visibleFaces.forEach { (face, rotCorners, normalAndZ) ->
                    val rotNormal = normalAndZ.first
                    val light = dot3(rotNormal, lightDir).coerceIn(0f, 1f)
                    val baseLight = Color(0xFFFFFEFA)
                    val baseShadow = Color(0xFFD6DAE2)
                    val faceColor = blendColor(baseShadow, baseLight, 0.28f + light * 0.72f)
                    val edgeColor = blendColor(Color(0xFF8B929E), accentColor, 0.32f)

                    val pts = rotCorners.map(::project)
                    val facePath = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        lineTo(pts[1].x, pts[1].y)
                        lineTo(pts[2].x, pts[2].y)
                        lineTo(pts[3].x, pts[3].y)
                        close()
                    }
                    // Solid face fill + thick rounded edge seam
                    drawPath(path = facePath, color = faceColor)
                    drawPath(
                        path = facePath,
                        color = edgeColor,
                        style = Stroke(width = cubeHalf * 0.14f, join = StrokeJoin.Round, cap = StrokeCap.Round),
                    )
                    // Subtle inner ivory bevel highlight
                    drawPath(
                        path = facePath,
                        color = Color.White.copy(alpha = 0.45f * light),
                        style = Stroke(width = cubeHalf * 0.05f, join = StrokeJoin.Round),
                    )

                    // Project pips directly onto the 3D plane of THIS face
                    val c0 = rotCorners[0]
                    val c1 = rotCorners[1]
                    val c3 = rotCorners[3]
                    val center3 = Vec3(
                        (rotCorners[0].x + rotCorners[2].x) * 0.5f,
                        (rotCorners[0].y + rotCorners[2].y) * 0.5f,
                        (rotCorners[0].z + rotCorners[2].z) * 0.5f,
                    )
                    val uAxis = Vec3((c1.x - c0.x) * 0.5f, (c1.y - c0.y) * 0.5f, (c1.z - c0.z) * 0.5f)
                    val vAxis = Vec3((c3.x - c0.x) * 0.5f, (c3.y - c0.y) * 0.5f, (c3.z - c0.z) * 0.5f)
                    val pipColor = if (face.faceValue == 6) accentColor else Color(0xFF1F242B)
                    val pipBaseRadius = cubeHalf * 0.175f * rotNormal.z.coerceIn(0.45f, 1f)

                    normalizedPipPositions(face.faceValue).forEach { (u, v) ->
                        val p3 = Vec3(
                            center3.x + uAxis.x * u + vAxis.x * v,
                            center3.y + uAxis.y * u + vAxis.y * v,
                            center3.z + uAxis.z * u + vAxis.z * v,
                        )
                        val p2 = project(p3)
                        val pScale = camDist / (camDist - p3.z)
                        drawCircle(
                            color = pipColor.copy(alpha = (0.55f + 0.45f * rotNormal.z).coerceIn(0.3f, 1f)),
                            radius = (pipBaseRadius * pScale).coerceAtLeast(1.8f),
                            center = p2,
                        )
                    }
                }
            }
        }
    } else {
        // Chunky settled 3D-beveled ivory die face (crystal-clear reading!)
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = displayScale
                    scaleY = displayScale
                    alpha = if (enabled) 1f else 0.84f
                }
                .shadow(if (enabled) 7.dp else 3.dp, RoundedCornerShape(12.dp)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = this.size.minDimension * 0.03f
                val side = this.size.minDimension - pad * 2f
                val corner = side * 0.22f

                // Bottom beveled depth slab so the die looks thick, never flat paper
                drawRoundRect(
                    color = Color(0xFFBDC3CE),
                    topLeft = Offset(pad, pad + side * 0.055f),
                    size = Size(side, side * 0.96f),
                    cornerRadius = CornerRadius(corner, corner),
                )
                // Main top ivory face with subtle convex sheen
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White,
                            palette.diceBg,
                            blendColor(palette.diceBg, Color(0xFFD5DAE3), 0.35f),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(this.size.width, this.size.height),
                    ),
                    topLeft = Offset(pad, pad),
                    size = Size(side, side * 0.95f),
                    cornerRadius = CornerRadius(corner, corner),
                )
                // Active color rim
                drawRoundRect(
                    color = when {
                        enabled -> accentColor
                        shownValue == 6 -> accentColor.copy(alpha = 0.72f)
                        else -> palette.diceBorder
                    },
                    topLeft = Offset(pad, pad),
                    size = Size(side, side * 0.95f),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = side * 0.055f),
                )

                val pipRadius = side * 0.098f
                val cX = this.size.width / 2f
                val cY = pad + (side * 0.95f) / 2f
                val off = side * 0.26f
                val pipColor = if (shownValue == 6) accentColor else palette.dicePip
                val pipCoords = when (shownValue) {
                    1 -> listOf(Offset(cX, cY))
                    2 -> listOf(Offset(cX - off, cY - off), Offset(cX + off, cY + off))
                    3 -> listOf(Offset(cX - off, cY - off), Offset(cX, cY), Offset(cX + off, cY + off))
                    4 -> listOf(
                        Offset(cX - off, cY - off), Offset(cX + off, cY - off),
                        Offset(cX - off, cY + off), Offset(cX + off, cY + off),
                    )
                    5 -> listOf(
                        Offset(cX - off, cY - off), Offset(cX + off, cY - off),
                        Offset(cX, cY),
                        Offset(cX - off, cY + off), Offset(cX + off, cY + off),
                    )
                    else -> listOf(
                        Offset(cX - off, cY - off), Offset(cX + off, cY - off),
                        Offset(cX - off, cY), Offset(cX + off, cY),
                        Offset(cX - off, cY + off), Offset(cX + off, cY + off),
                    )
                }
                pipCoords.forEach { pt ->
                    drawCircle(color = Color.Black.copy(alpha = 0.16f), radius = pipRadius, center = Offset(pt.x, pt.y + 1.5f))
                    drawCircle(color = pipColor, radius = pipRadius, center = pt)
                }
            }
        }
    }
}

private fun Color.compositeOverSafe(bg: Color): Color {
    val a = this.alpha
    return Color(
        red = this.red * a + bg.red * (1f - a),
        green = this.green * a + bg.green * (1f - a),
        blue = this.blue * a + bg.blue * (1f - a),
        alpha = 1f,
    )
}
