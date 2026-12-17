package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class TuxedoCatAction {
  SLEEPING,
  WALKING,
  JUMPING,
  PEEKING,
  SITTING,
  PETTED_HAPPY,
}

enum class TuxedoCatLayer {
  BEHIND_UX,
  ON_TOP_UX,
}

@Stable
class TuxedoCatController(
  initialAction: TuxedoCatAction = TuxedoCatAction.SLEEPING,
  initialXFraction: Float = 0.16f,
  initialBehindUx: Boolean = false,
) {
  var action by mutableStateOf(initialAction)
    internal set

  /** Normalized horizontal anchor across the bottom container (`0.08f` .. `0.92f`). */
  val xFractionAnim = Animatable(initialXFraction)

  /** Vertical offset in dp relative to the bar top ledge (`0f` = resting on ledge, negative = jumping up, positive = tucked behind). */
  val yOffsetDpAnim = Animatable(if (initialBehindUx && initialAction == TuxedoCatAction.PEEKING) 8f else 0f)

  var facingRight by mutableStateOf(true)
    internal set

  var isBehindUx by mutableStateOf(initialBehindUx)
    internal set

  var frameTick by mutableIntStateOf(0)
    internal set

  var heartBurstNonce by mutableIntStateOf(0)
    internal set

  var isPetted by mutableStateOf(false)
    internal set

  internal var wakeSignalNonce by mutableIntStateOf(0)

  fun petCat() {
    isPetted = true
    action = TuxedoCatAction.PETTED_HAPPY
    heartBurstNonce++
  }

  /** Subtle curiosity reaction when the user switches tabs or completes an action. */
  fun nudgeCuriosity() {
    wakeSignalNonce++
  }
}

@Composable
fun rememberTuxedoCatController(): TuxedoCatController {
  return remember { TuxedoCatController() }
}

/**
 * Coordinates the tuxedo cat's autonomous life cycle:
 * spends most of the time curled up sleeping (~65-70%), interspersed with walking
 * behind and on top of the bottom UX elements, playful jumps, and peeking.
 */
@Composable
fun TuxedoCatBehaviorEffect(
  controller: TuxedoCatController,
  enabled: Boolean = true,
) {
  // Steady 300ms pixel-frame clock for breathing, walking stride, blinking, and floating Z/hearts
  LaunchedEffect(enabled) {
    if (!enabled) return@LaunchedEffect
    while (true) {
      delay(260L)
      controller.frameTick = (controller.frameTick + 1) % 10_000
    }
  }

  // Heart burst recovery: after ~2.4s of happy purring & hearts, return gently to rest
  LaunchedEffect(controller.heartBurstNonce, enabled) {
    if (!enabled || controller.heartBurstNonce == 0) return@LaunchedEffect
    // Playful little hop on touch
    controller.yOffsetDpAnim.animateTo(-7f, animationSpec = tween(140, easing = FastOutSlowInEasing))
    controller.yOffsetDpAnim.animateTo(0f, animationSpec = tween(180, easing = FastOutSlowInEasing))
    delay(2_000L)
    controller.isPetted = false
    if (controller.action == TuxedoCatAction.PETTED_HAPPY) {
      controller.action = TuxedoCatAction.SLEEPING
    }
  }

  // Main autonomous AI loop (sleep-dominant, moving both behind and in front of bottom UX)
  LaunchedEffect(enabled) {
    if (!enabled) return@LaunchedEffect
    // Start curled up sleeping on the left ledge of the bottom bar
    controller.action = TuxedoCatAction.SLEEPING
    controller.isBehindUx = false
    controller.xFractionAnim.snapTo(0.16f)
    controller.yOffsetDpAnim.snapTo(0f)

    // Anchors along the bottom bar (avoiding center Publish button except when passing BEHIND or jumping OVER)
    val ledgeSpots = listOf(0.12f, 0.27f, 0.73f, 0.88f)
    var cycleCount = 0

    while (true) {
      if (controller.isPetted) {
        delay(250L)
        continue
      }

      // 1. Sleep majority of the time (11–18 seconds per nap)
      controller.action = TuxedoCatAction.SLEEPING
      val napMs = Random.nextLong(11_000L, 17_500L)
      val napEndCheckStep = 400L
      var elapsed = 0L
      val initialWakeNonce = controller.wakeSignalNonce
      while (elapsed < napMs && !controller.isPetted && controller.wakeSignalNonce == initialWakeNonce) {
        delay(napEndCheckStep)
        elapsed += napEndCheckStep
      }
      if (controller.isPetted) continue

      // 2. Wake up & subtle sit/blink
      controller.action = TuxedoCatAction.SITTING
      delay(if (controller.wakeSignalNonce != initialWakeNonce) 900L else 1_800L)
      if (controller.isPetted) continue

      cycleCount++
      val currentX = controller.xFractionAnim.value
      val targetX = ledgeSpots.filter { abs(it - currentX) > 0.12f }.random()
      val crossesCenter = (currentX < 0.5f && targetX > 0.5f) || (currentX > 0.5f && targetX < 0.5f)

      controller.facingRight = targetX >= currentX

      if (crossesCenter && cycleCount % 2 == 0) {
        // Walk BEHIND the bottom bar and behind the center circular Publish button!
        controller.action = TuxedoCatAction.JUMPING
        controller.yOffsetDpAnim.animateTo(-14f, tween(220, easing = FastOutSlowInEasing))
        controller.isBehindUx = true
        controller.yOffsetDpAnim.animateTo(5f, tween(220, easing = FastOutSlowInEasing))

        controller.action = TuxedoCatAction.WALKING
        val walkMs = (abs(targetX - currentX) * 4_200f).roundToInt().coerceIn(1_400, 3_600)
        controller.xFractionAnim.animateTo(
          targetValue = targetX,
          animationSpec = tween(durationMillis = walkMs, easing = LinearEasing),
        )
        if (controller.isPetted) continue

        // Peek adorably from behind the top ledge for a moment
        controller.action = TuxedoCatAction.PEEKING
        controller.yOffsetDpAnim.animateTo(4f, tween(240))
        delay(2_800L)
        if (controller.isPetted) continue

        // Hop back up ON TOP of the bottom bar ledge
        if (cycleCount % 4 == 0) {
          controller.action = TuxedoCatAction.JUMPING
          controller.yOffsetDpAnim.animateTo(-18f, tween(240, easing = FastOutSlowInEasing))
          controller.isBehindUx = false
          controller.yOffsetDpAnim.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        }
      } else {
        // Walk or hop ON TOP of the bottom bar ledge (or behind when tucked)
        val shouldBeBehind = cycleCount % 3 == 1
        if (shouldBeBehind != controller.isBehindUx) {
          controller.action = TuxedoCatAction.JUMPING
          controller.yOffsetDpAnim.animateTo(-16f, tween(230, easing = FastOutSlowInEasing))
          controller.isBehindUx = shouldBeBehind
          controller.yOffsetDpAnim.animateTo(
            targetValue = if (shouldBeBehind) 4f else 0f,
            animationSpec = tween(230, easing = FastOutSlowInEasing),
          )
        }

        if (crossesCenter && !controller.isBehindUx) {
          // Cute arc jump right over the center Publish button so it never parks on top of it!
          val midBeforeCenter = if (controller.facingRight) 0.34f else 0.66f
          val midAfterCenter = if (controller.facingRight) 0.66f else 0.34f

          controller.action = TuxedoCatAction.WALKING
          val firstLegMs = (abs(midBeforeCenter - currentX) * 3_800f).roundToInt().coerceIn(500, 1_800)
          controller.xFractionAnim.animateTo(midBeforeCenter, tween(firstLegMs, easing = LinearEasing))
          if (controller.isPetted) continue

          // Jump over center circular button
          controller.action = TuxedoCatAction.JUMPING
          val jumpJob = launch {
            controller.yOffsetDpAnim.animateTo(-34f, tween(310, easing = FastOutSlowInEasing))
            controller.yOffsetDpAnim.animateTo(0f, tween(310, easing = FastOutSlowInEasing))
          }
          controller.xFractionAnim.animateTo(midAfterCenter, tween(620, easing = FastOutSlowInEasing))
          jumpJob.join()
          if (controller.isPetted) continue

          controller.action = TuxedoCatAction.WALKING
          val finalLegMs = (abs(targetX - midAfterCenter) * 3_800f).roundToInt().coerceIn(500, 1_800)
          controller.xFractionAnim.animateTo(targetX, tween(finalLegMs, easing = LinearEasing))
        } else {
          controller.action = TuxedoCatAction.WALKING
          val walkMs = (abs(targetX - currentX) * 3_800f).roundToInt().coerceIn(1_100, 3_000)
          controller.xFractionAnim.animateTo(targetX, tween(walkMs, easing = LinearEasing))
        }
        if (controller.isPetted) continue

        // Brief sit & ear twitch before curling back to sleep
        controller.action = if (controller.isBehindUx) TuxedoCatAction.PEEKING else TuxedoCatAction.SITTING
        delay(2_000L)
      }
    }
  }
}

/**
 * Renders the tuxedo cat on either the [TuxedoCatLayer.BEHIND_UX] or [TuxedoCatLayer.ON_TOP_UX]
 * pass so it can seamlessly walk, jump, peek, and nap both behind and in front of bottom UX elements
 * while keeping all navigation touch targets unobstructed.
 */
@Composable
fun TuxedoCatOverlaySlot(
  controller: TuxedoCatController,
  layer: TuxedoCatLayer,
  modifier: Modifier = Modifier,
) {
  val isVisibleInThisLayer = when (layer) {
    TuxedoCatLayer.BEHIND_UX -> controller.isBehindUx
    TuxedoCatLayer.ON_TOP_UX -> !controller.isBehindUx
  }
  if (!isVisibleInThisLayer) return

  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val spriteSizeDp = 42.dp
  val heartCanvasHeightDp = 40.dp
  var dragAccumulator by remember { mutableFloatStateOf(0f) }

  // Floating hearts animation progress (0f -> 1f) triggered on each pet
  val heartProgress = remember { Animatable(1f) }
  LaunchedEffect(controller.heartBurstNonce) {
    if (controller.heartBurstNonce > 0) {
      heartProgress.snapTo(0f)
      heartProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 1_500, easing = FastOutSlowInEasing),
      )
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(spriteSizeDp + heartCanvasHeightDp),
  ) {
    val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val spriteWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.toPx() }
    val usableWidthPx = (maxWidthPx - spriteWidthPx).coerceAtLeast(0f)
    val xPx = (controller.xFractionAnim.value.coerceIn(0f, 1f) * usableWidthPx).roundToInt()
    val yDp = controller.yOffsetDpAnim.value

    // Subtle sleeping breathing / walking bounce / petting purr wiggle
    val tick = controller.frameTick
    val purrOffsetX = if (controller.action == TuxedoCatAction.PETTED_HAPPY && tick % 2 == 1) 1.dp else 0.dp

    // Never intercept pointer touches anywhere over the centered Publish circular button
    val nearCenterPublishButton = controller.xFractionAnim.value in 0.36f..0.64f

    Box(
      contentAlignment = Alignment.BottomCenter,
      modifier = Modifier
        .offset { IntOffset(xPx, 0) }
        .offset(x = purrOffsetX, y = yDp.dp)
        .size(width = 48.dp, height = spriteSizeDp + heartCanvasHeightDp),
    ) {
      // Floating pixel hearts above the cat when petted
      if (heartProgress.value < 0.99f) {
        Canvas(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .size(width = 48.dp, height = 46.dp),
        ) {
          drawPixelHearts(progress = heartProgress.value)
        }
      }

      // 48.dp minimum touch target strictly around the cat sprite itself
      val touchModifier = if (!nearCenterPublishButton) {
        Modifier
          .minimumInteractiveComponentSize()
          .size(48.dp)
          .semantics {
            contentDescription = "Gatito tuxedo de SafePet, toca o desliza para acariciar"
          }
          .pointerInput(controller) {
            detectHorizontalDragGestures(
              onDragStart = { dragAccumulator = 0f },
              onHorizontalDrag = { _, dragAmount ->
                dragAccumulator += abs(dragAmount)
                if (dragAccumulator > 18f) {
                  dragAccumulator = 0f
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  controller.petCat()
                }
              },
            )
          }
          .clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
          ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            controller.petCat()
          }
          .testTag("tuxedo_cat_companion")
      } else {
        Modifier
          .size(48.dp)
          .testTag("tuxedo_cat_companion_behind")
      }

      Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = touchModifier.align(Alignment.BottomCenter),
      ) {
        val currentSprite = remember(controller.action, tick) {
          TuxedoCatSprites.frameFor(controller.action, tick)
        }
        val showSleepZ = controller.action == TuxedoCatAction.SLEEPING
        val flipHorizontal = !controller.facingRight &&
          (controller.action == TuxedoCatAction.WALKING || controller.action == TuxedoCatAction.JUMPING)

        Canvas(modifier = Modifier.size(spriteSizeDp)) {
          if (flipHorizontal) {
            scale(scaleX = -1f, scaleY = 1f, pivot = center) {
              drawPixelMatrix(currentSprite)
            }
          } else {
            drawPixelMatrix(currentSprite)
          }
          if (showSleepZ) {
            drawSleepPixelZ(tick = tick)
          }
        }
      }
    }
  }
}

private fun DrawScope.drawPixelMatrix(rows: List<String>) {
  val rowCount = rows.size
  val colCount = rows.firstOrNull()?.length ?: return
  val pxW = size.width / colCount
  val pxH = size.height / rowCount
  // Slight +0.35f overlap avoids hairline seams between adjacent integer pixels on fractional DPI screens
  val cellSize = Size(pxW + 0.35f, pxH + 0.35f)

  for (r in 0 until rowCount) {
    val line = rows[r]
    for (c in 0 until line.length) {
      val color = TuxedoCatSprites.paletteColor(line[c]) ?: continue
      drawRect(
        color = color,
        topLeft = Offset(c * pxW, r * pxH),
        size = cellSize,
      )
    }
  }
}

private fun DrawScope.drawSleepPixelZ(tick: Int) {
  val phase = tick % 6
  val colSize = size.width / 16f
  val rowSize = size.height / 14f
  val zColor = Color(0xFF6B5B95).copy(alpha = 0.85f)

  // Tiny drifting pixel 'z' rising smoothly during sleep
  val liftRows = phase * 0.45f
  val baseCol = 11.5f + (phase % 2) * 0.3f
  val baseRow = (3.2f - liftRows).coerceAtLeast(0.2f)

  val zCoords = listOf(
    0 to 0, 1 to 0, 2 to 0,
    1 to 1,
    0 to 2, 1 to 2, 2 to 2,
  )
  val pixel = Size(colSize * 0.85f, rowSize * 0.85f)
  zCoords.forEach { (dx, dy) ->
    drawRect(
      color = zColor,
      topLeft = Offset((baseCol + dx * 0.75f) * colSize, (baseRow + dy * 0.75f) * rowSize),
      size = pixel,
    )
  }
}

private fun DrawScope.drawPixelHearts(progress: Float) {
  val heartGrid = listOf(
    ".RR.RR.",
    "RRRRRRR",
    "RRRRRRR",
    ".RRRRR.",
    "..RRR..",
    "...R...",
  )
  val specs = listOf(
    Triple(0.22f, 0.0f, 1.0f),
    Triple(0.54f, 0.14f, 0.85f),
    Triple(0.76f, 0.06f, 0.92f),
  )
  val px = 2.6f * (size.width / 120f).coerceAtLeast(1.8f)

  specs.forEachIndexed { idx, (xFrac, delayFrac, scaleMul) ->
    val localP = ((progress - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
    if (localP <= 0f || localP >= 1f) return@forEachIndexed
    val alpha = if (localP < 0.25f) localP / 0.25f else (1f - localP) / 0.75f
    val swayX = sin(localP * 6.0 + idx * 1.5).toFloat() * (size.width * 0.07f)
    val startX = size.width * xFrac + swayX - (heartGrid[0].length * px * scaleMul) / 2f
    val startY = size.height * (0.82f - localP * 0.72f)
    val heartColor = if (idx == 1) Color(0xFFFF7A8A) else Color(0xFFFF4D67)
    val tinted = heartColor.copy(alpha = alpha.coerceIn(0f, 1f))
    val cell = Size(px * scaleMul + 0.3f, px * scaleMul + 0.3f)

    for (r in heartGrid.indices) {
      val line = heartGrid[r]
      for (c in line.indices) {
        if (line[c] == 'R') {
          drawRect(
            color = tinted,
            topLeft = Offset(startX + c * px * scaleMul, startY + r * px * scaleMul),
            size = cell,
          )
        }
      }
    }
  }
}

internal object TuxedoCatSprites {
  private val TuxedoBlack = Color(0xFF1E1C24)
  private val CharcoalShade = Color(0xFF393645)
  private val CrispWhite = Color(0xFFFFFBF7)
  private val SoftOutline = Color(0xFFD9CFC8)
  private val PinkAccent = Color(0xFFF48FB1)
  private val EmeraldEye = Color(0xFF7BE0A0)

  fun paletteColor(ch: Char): Color? = when (ch) {
    'K' -> TuxedoBlack
    'D' -> CharcoalShade
    'W' -> CrispWhite
    'S' -> SoftOutline
    'P' -> PinkAccent
    'E' -> EmeraldEye
    else -> null
  }

  val SIT_IDLE = listOf(
    "..KK......KK....",
    ".KPKK....KKPK...",
    ".KKKKKKKKKKKK...",
    ".KKKEKKKKEKKK...",
    ".KKKKWPPWKKKK...",
    "..KKWWWWWWKK....",
    "...KKWWWWKK.....",
    "..KKKWWWWKKK..KK",
    "..KKKWWWWKKKKKWK",
    "..KKKWWWWKKKKKK.",
    "..KKKWWWWKKK....",
    "..SWWKKKKWWS....",
    "...SS....SS.....",
    "................",
  )

  val SIT_BLINK = listOf(
    "..KK......KK....",
    ".KPKK....KKPK...",
    ".KKKKKKKKKKKK...",
    ".KKKDKKKKDKKK...",
    ".KKKKWPPWKKKK...",
    "..KKWWWWWWKK....",
    "...KKWWWWKK.....",
    "..KKKWWWWKKK..KK",
    "..KKKWWWWKKKKKWK",
    "..KKKWWWWKKKKKK.",
    "..KKKWWWWKKK....",
    "..SWWKKKKWWS....",
    "...SS....SS.....",
    "................",
  )

  val HAPPY_PURR = listOf(
    "..KK......KK....",
    ".KPKK....KKPK...",
    ".KKKKKKKKKKKK...",
    ".KKKDKKKKDKKK...",
    "..KPWWPPWWPK....",
    "..KKWWWWWWKK....",
    "...KKWWWWKK.....",
    "..KKKWWWWKKK.KK.",
    "..KKKWWWWKKKKWK.",
    "..KKKWWWWKKKKK..",
    "..KKKWWWWKKK....",
    "..SWWKKKKWWS....",
    "...SS....SS.....",
    "................",
  )

  val HAPPY_PURR_ALT = listOf(
    "................",
    "..KK......KK....",
    ".KPKK....KKPK...",
    ".KKKKKKKKKKKK...",
    ".KKKDKKKKDKKK...",
    "..KPWWPPWWPK....",
    "..KKWWWWWWKK....",
    "...KKWWWWKK..KK.",
    "..KKKWWWWKKKKWK.",
    "..KKKWWWWKKKKK..",
    "..KKKWWWWKKK....",
    "..SWWKKKKWWS....",
    "...SS....SS.....",
    "................",
  )

  val SLEEP_1 = listOf(
    "................",
    "................",
    "................",
    "................",
    "................",
    "....KK....KK....",
    "...KPKKKKKPK....",
    "...KKKKKKKKKK...",
    "..KKDDKKKKDDKK..",
    ".KKKKWPPWKKKKKK.",
    ".KKKKWWWWKKKKWK.",
    ".SWWKKKKKKKKKKK.",
    "..SSSSSSSSSSSS..",
    "................",
  )

  val SLEEP_2 = listOf(
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "....KK....KK....",
    "...KPKKKKKPK....",
    "...KKKKKKKKKK...",
    "..KKDDKKKKDDKK..",
    ".KKKKWPPWKKKKWK.",
    ".SWWKKKKKKKKKKK.",
    "..SSSSSSSSSSSS..",
    "................",
  )

  val WALK_1 = listOf(
    "........KK..KK..",
    ".......KPKKKPK..",
    ".......KKKKKKK..",
    ".......KKKEKKK..",
    ".......KKKKWWP..",
    ".KK.....KKWWWW..",
    "KWK....KKKKKWW..",
    ".KK...KKKKKKKK..",
    "..KKKKKKKKKKKK..",
    "...KKKKKKWWKKK..",
    "...KKK....KKK...",
    "..SWWK....SWWK..",
    "...SS......SS...",
    "................",
  )

  val WALK_2 = listOf(
    "................",
    "........KK..KK..",
    ".......KPKKKPK..",
    ".......KKKKKKK..",
    ".......KKKEKKK..",
    ".KK....KKKKWWP..",
    "KWK.....KKWWWW..",
    ".KK...KKKKKKKK..",
    "..KKKKKKKKKKKK..",
    "...KKKKKKWWKKK..",
    "....KKK..KKK....",
    "....SWWK.SWWK...",
    ".....SS...SS....",
    "................",
  )

  val WALK_3 = listOf(
    "........KK..KK..",
    ".......KPKKKPK..",
    ".......KKKKKKK..",
    ".......KKKEKKK..",
    ".......KKKKWWP..",
    "..KK....KKWWWW..",
    ".KWK...KKKKKWW..",
    "..KK..KKKKKKKK..",
    "..KKKKKKKKKKKK..",
    "...KKKKKKWWKKK..",
    "..KKK......KKK..",
    ".SWWK......SWWK.",
    "..SS........SS..",
    "................",
  )

  val JUMP = listOf(
    ".......KK..KK...",
    "......KPKKKPK...",
    "......KKKKKKK...",
    "......KKKEKKK...",
    "..KK..KKKKWWP...",
    ".KWK.KKKKKKWW...",
    "..KKKKKKKKKK....",
    "...KKKKKWWK.....",
    "..SWW....SWW....",
    "...SS.....SS....",
    "................",
    "................",
    "................",
    "................",
  )

  val PEEK_BEHIND = listOf(
    "................",
    "................",
    "................",
    "................",
    "................",
    "..KK......KK....",
    ".KPKK....KKPK...",
    ".KKKKKKKKKKKK...",
    ".KKKEKKKKEKKK...",
    ".KKKKWPPWKKKK...",
    ".KKKKKKKKKKKK...",
    ".SWWKWWWWKWWS...",
    "..SS.KKKK.SS....",
    ".....KKKK.......",
  )

  val ALL_FRAMES: List<List<String>> = listOf(
    SIT_IDLE,
    SIT_BLINK,
    HAPPY_PURR,
    HAPPY_PURR_ALT,
    SLEEP_1,
    SLEEP_2,
    WALK_1,
    WALK_2,
    WALK_3,
    JUMP,
    PEEK_BEHIND,
  )

  fun frameFor(action: TuxedoCatAction, tick: Int): List<String> = when (action) {
    TuxedoCatAction.SLEEPING -> if ((tick / 4) % 2 == 0) SLEEP_1 else SLEEP_2
    TuxedoCatAction.WALKING -> when (tick % 4) {
      0 -> WALK_1
      1 -> WALK_2
      2 -> WALK_3
      else -> WALK_2
    }
    TuxedoCatAction.JUMPING -> JUMP
    TuxedoCatAction.PEEKING -> PEEK_BEHIND
    TuxedoCatAction.SITTING -> if (tick % 9 == 0) SIT_BLINK else SIT_IDLE
    TuxedoCatAction.PETTED_HAPPY -> if (tick % 2 == 0) HAPPY_PURR else HAPPY_PURR_ALT
  }
}
