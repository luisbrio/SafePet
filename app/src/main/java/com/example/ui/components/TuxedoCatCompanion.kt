package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.util.CompanionPet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class TuxedoCatAction {
  SLEEPING,
  LAYING_DOWN,
  WALKING,
  JUMPING,
  PEEKING,
  SITTING,
  GROOMING,
  SCRATCHING,
  DIGGING_BONE,
  PETTED_HAPPY,
  GRABBED,
  FALLING,
  LANDING,
  HIDDEN_OFFSCREEN,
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

  /** Normalized horizontal anchor across the bottom container (may exceed 0f..1f during edge leaps). */
  val xFractionAnim = Animatable(initialXFraction)

  /** Vertical offset in dp relative to the bar top ledge (`0f` = resting on ledge, negative = lifted/jumping up, positive = tucked behind). */
  val yOffsetDpAnim = Animatable(if (initialBehindUx && initialAction == TuxedoCatAction.PEEKING) 5f else 0f)

  /** Normalized progress (`0f`..`1f`) across the 6-frame jump sprite row. */
  val jumpProgressAnim = Animatable(0.5f)

  /** Active frame index (`1..5`) within the landing row once the cat touches ground. */
  var landingFrameCol by mutableIntStateOf(1)
    internal set

  /** Active frame index (`0..5`) within the grooming/licking row before sleeping. */
  var groomingFrameCol by mutableIntStateOf(0)
    internal set

  /** Active frame index within puppy-specific routines (laying down, scratching, bone digging). */
  var dogSpecialFrameCol by mutableIntStateOf(0)
    internal set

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

  var isDragging by mutableStateOf(false)
    internal set

  var isUserDropActive by mutableStateOf(false)
    internal set

  internal var dragTiltDeg by mutableFloatStateOf(0f)

  internal var releaseNonce by mutableIntStateOf(0)

  internal var wakeSignalNonce by mutableIntStateOf(0)

  val isBusyWithUser: Boolean
    get() = isDragging || isPetted || isUserDropActive

  fun petCat() {
    if (isDragging || isUserDropActive) return
    isPetted = true
    action = TuxedoCatAction.PETTED_HAPPY
    heartBurstNonce++
  }

  fun startGrab() {
    isPetted = false
    isUserDropActive = false
    isDragging = true
    isBehindUx = false
    dragTiltDeg = 0f
    action = TuxedoCatAction.GRABBED
  }

  fun releaseFromGrab() {
    if (!isDragging && action != TuxedoCatAction.GRABBED) return
    isDragging = false
    isUserDropActive = true
    dragTiltDeg = 0f
    action = TuxedoCatAction.FALLING
    releaseNonce++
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
 * Coordinates the companion pet's autonomous life cycle (supporting both Cat 6x7 and Dog 6x10 sprite sheets).
 * Pauses cleanly during user petting, grabbing, falling/balloon floating, and landing physics.
 */
@Composable
fun TuxedoCatBehaviorEffect(
  controller: TuxedoCatController,
  enabled: Boolean = true,
  pet: CompanionPet = CompanionPet.CAT,
) {
  // Steady 160ms frame clock for smooth walking, running, wagging, purring, and sleep cycles
  LaunchedEffect(enabled) {
    if (!enabled) return@LaunchedEffect
    while (true) {
      delay(160L)
      controller.frameTick = (controller.frameTick + 1) % 10_000
    }
  }

  // Heart burst recovery: after ~2.4s of happy wagging/purring & hearts, return gently to rest
  LaunchedEffect(controller.heartBurstNonce, enabled, pet) {
    if (!enabled || controller.heartBurstNonce == 0) return@LaunchedEffect
    if (controller.isDragging) return@LaunchedEffect
    val settleY = if (controller.isBehindUx) 5f else 0f
    controller.yOffsetDpAnim.animateTo(settleY - 6f, animationSpec = tween(140, easing = FastOutSlowInEasing))
    controller.yOffsetDpAnim.animateTo(settleY, animationSpec = tween(180, easing = FastOutSlowInEasing))
    delay(2_100L)
    controller.isPetted = false
    if (controller.action == TuxedoCatAction.PETTED_HAPPY) {
      if (controller.isBehindUx) {
        controller.isBehindUx = false
        controller.yOffsetDpAnim.animateTo(0f, animationSpec = tween(180, easing = FastOutSlowInEasing))
      }
      controller.action = TuxedoCatAction.SLEEPING
    }
  }

  // Gravity drop (cat) or gentle red-balloon descent + POP landing (dog) after releasing from grab
  LaunchedEffect(controller.releaseNonce, enabled, pet) {
    if (!enabled || controller.releaseNonce == 0) return@LaunchedEffect
    if (controller.isDragging) return@LaunchedEffect

    controller.isUserDropActive = true
    try {
      controller.isBehindUx = false
      val dropHeightDp = (-controller.yOffsetDpAnim.value).coerceAtLeast(0f)
      controller.action = TuxedoCatAction.FALLING

      if (dropHeightDp > 1f) {
        if (pet == CompanionPet.DOG) {
          val balloonFallMs = (sqrt(dropHeightDp.toDouble()) * 46.0).roundToInt().coerceIn(420, 1_150)
          controller.yOffsetDpAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(
              durationMillis = balloonFallMs,
              easing = CubicBezierEasing(0.32f, 0.08f, 0.62f, 0.96f),
            ),
          )
        } else {
          val fallMs = (sqrt(dropHeightDp.toDouble()) * 26.0).roundToInt().coerceIn(150, 620)
          controller.yOffsetDpAnim.animateTo(
            targetValue = 0f,
            animationSpec = tween(
              durationMillis = fallMs,
              easing = CubicBezierEasing(0.45f, 0f, 0.95f, 0.65f),
            ),
          )
        }
      } else {
        controller.yOffsetDpAnim.snapTo(0f)
      }
      if (controller.isDragging) return@LaunchedEffect

      // Ground contact landing sequence
      controller.action = TuxedoCatAction.LANDING
      val frameDurations = if (pet == CompanionPet.DOG) {
        listOf(
          0 to 120L,  // POP! text burst
          1 to 130L,  // confetti explosion
          2 to 130L,  // floating confetti scraps
          3 to 110L,  // happy crouch
          4 to 110L,  // standing alert
          5 to 220L,  // tail wagging happy
        )
      } else {
        listOf(
          1 to 75L,   // first paw contact
          2 to 130L,  // cushioned low crouch
          3 to 95L,   // rising
          4 to 95L,   // upright step
          5 to 220L,  // alert standing pose
        )
      }
      for ((col, stepDelay) in frameDurations) {
        if (controller.isDragging) return@LaunchedEffect
        controller.landingFrameCol = col
        delay(stepDelay)
      }

      // If dropped right on top of the centered Publish circular button, scoot aside cleanly
      val xNow = controller.xFractionAnim.value
      if (xNow in 0.36f..0.64f) {
        val safeTarget = if (xNow < 0.5f) 0.27f else 0.73f
        controller.facingRight = safeTarget >= xNow
        controller.action = TuxedoCatAction.WALKING
        controller.xFractionAnim.animateTo(safeTarget, tween(650, easing = LinearEasing))
      }

      if (!controller.isDragging) {
        controller.action = TuxedoCatAction.SITTING
        delay(900L)
      }
    } finally {
      if (!controller.isDragging) {
        controller.isUserDropActive = false
      }
    }
  }

  // Main autonomous AI loop (auto-cancels cleanly whenever user interacts or switches companion)
  val busy = controller.isBusyWithUser
  LaunchedEffect(enabled, busy, pet) {
    if (!enabled || busy) return@LaunchedEffect

    val ledgeSpots = listOf(0.12f, 0.27f, 0.73f, 0.88f)
    val behindTuckDp = 5f
    var cycleCount = 0

    suspend fun playLandingTouchdown() {
      controller.action = TuxedoCatAction.LANDING
      val frameDurations = if (pet == CompanionPet.DOG) {
        listOf(3 to 95L, 4 to 110L, 5 to 200L)
      } else {
        listOf(1 to 70L, 2 to 110L, 3 to 85L, 4 to 85L, 5 to 160L)
      }
      for ((col, stepDelay) in frameDurations) {
        controller.landingFrameCol = col
        delay(stepDelay)
      }
    }

    suspend fun playGroomingRoutine() {
      controller.action = TuxedoCatAction.GROOMING
      // Raise paw -> lick paw & wash face twice -> lick chest -> lick hind leg -> cute blep (~3.5s)
      val sequence = listOf(
        0 to 360L,
        1 to 380L,
        2 to 420L,
        1 to 360L,
        2 to 420L,
        3 to 520L,
        4 to 580L,
        5 to 500L,
      )
      for ((col, stepDelay) in sequence) {
        controller.groomingFrameCol = col
        delay(stepDelay)
      }
    }

    suspend fun playDogScratchingRoutine() {
      controller.action = TuxedoCatAction.SCRATCHING
      val sequence = listOf(
        0 to 260L,
        1 to 180L,
        2 to 160L,
        3 to 160L,
        2 to 160L,
        3 to 160L,
        2 to 160L,
        3 to 180L,
        4 to 420L,
      )
      for ((col, stepDelay) in sequence) {
        controller.dogSpecialFrameCol = col
        delay(stepDelay)
      }
    }

    suspend fun playDogDigBoneRoutine() {
      controller.action = TuxedoCatAction.DIGGING_BONE
      val sequence = listOf(
        0 to 340L,
        1 to 260L,
        2 to 260L,
        1 to 260L,
        2 to 280L,
        3 to 480L,
        4 to 580L,
        5 to 750L,
      )
      for ((col, stepDelay) in sequence) {
        controller.dogSpecialFrameCol = col
        delay(stepDelay)
      }
    }

    suspend fun playDogLayingDownRoutine() {
      controller.action = TuxedoCatAction.LAYING_DOWN
      val sequence = listOf(
        0 to 220L,
        1 to 220L,
        2 to 220L,
        3 to 260L,
      )
      for ((col, stepDelay) in sequence) {
        controller.dogSpecialFrameCol = col
        delay(stepDelay)
      }
    }

    suspend fun ensureOnTopLedge() {
      if (controller.isBehindUx || abs(controller.yOffsetDpAnim.value) > 0.5f) {
        controller.action = TuxedoCatAction.JUMPING
        val hopUpJob = launch {
          controller.jumpProgressAnim.snapTo(0f)
          controller.jumpProgressAnim.animateTo(1f, tween(420, easing = LinearEasing))
        }
        controller.yOffsetDpAnim.animateTo(-18f, tween(210, easing = FastOutSlowInEasing))
        controller.isBehindUx = false
        controller.yOffsetDpAnim.animateTo(0f, tween(210, easing = FastOutSlowInEasing))
        hopUpJob.join()
      }
    }

    // If switching back from HIDDEN_OFFSCREEN when changing pets, ensure visibility on bar
    if (controller.action == TuxedoCatAction.HIDDEN_OFFSCREEN) {
      controller.xFractionAnim.snapTo(0.16f)
      controller.yOffsetDpAnim.snapTo(0f)
      controller.action = TuxedoCatAction.SITTING
    }

    while (true) {
      // Always hop back ON TOP of the bottom bar before tricks or curling up to sleep
      ensureOnTopLedge()

      if (cycleCount > 0) {
        if (pet == CompanionPet.DOG) {
          when (Random.nextInt(3)) {
            0 -> playDogScratchingRoutine()
            1 -> playDogDigBoneRoutine()
            else -> Unit
          }
          playDogLayingDownRoutine()
        } else if (Random.nextBoolean()) {
          playGroomingRoutine()
        }
      }

      // 1. Sleep majority of the time (11–17.5 seconds per nap) visibly on top of the bar
      controller.action = TuxedoCatAction.SLEEPING
      val napMs = Random.nextLong(11_000L, 17_500L)
      val napEndCheckStep = 360L
      var elapsed = 0L
      val initialWakeNonce = controller.wakeSignalNonce
      while (elapsed < napMs && controller.wakeSignalNonce == initialWakeNonce) {
        delay(napEndCheckStep)
        elapsed += napEndCheckStep
      }

      // 2. Wake up & brief upright look-around
      controller.action = TuxedoCatAction.SITTING
      delay(if (controller.wakeSignalNonce != initialWakeNonce) 800L else 1_400L)

      cycleCount++
      val currentX = controller.xFractionAnim.value

      when (cycleCount % 4) {
        1 -> {
          // Cycle 1: Behind-the-bar trot & peek (tucked only 5dp so head/ears/eyes stay visible!)
          val targetX = ledgeSpots.filter { abs(it - currentX) > 0.25f }.random()
          controller.facingRight = targetX >= currentX

          controller.action = TuxedoCatAction.JUMPING
          val dropJob = launch {
            controller.jumpProgressAnim.snapTo(0f)
            controller.jumpProgressAnim.animateTo(1f, tween(420, easing = LinearEasing))
          }
          controller.yOffsetDpAnim.animateTo(-16f, tween(210, easing = FastOutSlowInEasing))
          controller.isBehindUx = true
          controller.yOffsetDpAnim.animateTo(behindTuckDp, tween(210, easing = FastOutSlowInEasing))
          dropJob.join()

          controller.action = TuxedoCatAction.WALKING
          val walkMs = (abs(targetX - currentX) * 4_000f).roundToInt().coerceIn(1_400, 3_400)
          controller.xFractionAnim.animateTo(targetX, tween(walkMs, easing = LinearEasing))

          controller.action = TuxedoCatAction.PEEKING
          delay(2_200L)
          // Loop top's ensureOnTopLedge() will cleanly hop back up onto the bar before sleeping
        }

        2 -> {
          // Cycle 2: Cartoon screen-wrap run & leap off one edge, reappearing mid-leap from opposite edge!
          val goRight = currentX >= 0.5f
          val edgeRunX = if (goRight) 0.94f else 0.06f
          val exitX = if (goRight) 1.26f else -0.26f
          val enterX = if (goRight) -0.26f else 1.26f
          val landX = if (goRight) 0.14f else 0.86f

          controller.facingRight = goRight
          controller.action = TuxedoCatAction.WALKING
          val sprintMs = (abs(edgeRunX - currentX) * 2_600f).roundToInt().coerceIn(400, 1_400)
          controller.xFractionAnim.animateTo(edgeRunX, tween(sprintMs, easing = LinearEasing))

          // Leap out past screen edge
          controller.action = TuxedoCatAction.JUMPING
          val outProgress = launch {
            controller.jumpProgressAnim.snapTo(0f)
            controller.jumpProgressAnim.animateTo(0.55f, tween(380, easing = LinearEasing))
          }
          val outY = launch {
            controller.yOffsetDpAnim.animateTo(-34f, tween(380, easing = FastOutSlowInEasing))
          }
          controller.xFractionAnim.animateTo(exitX, tween(380, easing = LinearEasing))
          outProgress.join()
          outY.join()

          // Instant cartoon wrap to opposite side mid-air
          controller.xFractionAnim.snapTo(enterX)
          val inProgress = launch {
            controller.jumpProgressAnim.animateTo(1f, tween(520, easing = LinearEasing))
          }
          val inY = launch {
            controller.yOffsetDpAnim.animateTo(-44f, tween(180, easing = FastOutSlowInEasing))
            controller.yOffsetDpAnim.animateTo(0f, tween(340, easing = CubicBezierEasing(0.45f, 0f, 0.95f, 0.65f)))
          }
          controller.xFractionAnim.animateTo(landX, tween(520, easing = FastOutSlowInEasing))
          inProgress.join()
          inY.join()

          playLandingTouchdown()
          controller.action = TuxedoCatAction.SITTING
          delay(1_200L)
        }

        3 -> {
          // Cycle 3: Playful walk + arc jump directly over the center Publish button
          val targetX = ledgeSpots.filter {
            (currentX < 0.5f && it > 0.5f) || (currentX > 0.5f && it < 0.5f)
          }.random()
          controller.facingRight = targetX >= currentX

          val midBeforeCenter = if (controller.facingRight) 0.34f else 0.66f
          val midAfterCenter = if (controller.facingRight) 0.66f else 0.34f

          controller.action = TuxedoCatAction.WALKING
          val firstLegMs = (abs(midBeforeCenter - currentX) * 3_600f).roundToInt().coerceIn(500, 1_600)
          controller.xFractionAnim.animateTo(midBeforeCenter, tween(firstLegMs, easing = LinearEasing))

          controller.action = TuxedoCatAction.JUMPING
          val progressJob = launch {
            controller.jumpProgressAnim.snapTo(0f)
            controller.jumpProgressAnim.animateTo(1f, tween(640, easing = LinearEasing))
          }
          val jumpYJob = launch {
            controller.yOffsetDpAnim.animateTo(-38f, tween(320, easing = FastOutSlowInEasing))
            controller.yOffsetDpAnim.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
          }
          controller.xFractionAnim.animateTo(midAfterCenter, tween(640, easing = FastOutSlowInEasing))
          progressJob.join()
          jumpYJob.join()

          controller.action = TuxedoCatAction.WALKING
          val finalLegMs = (abs(targetX - midAfterCenter) * 3_600f).roundToInt().coerceIn(500, 1_600)
          controller.xFractionAnim.animateTo(targetX, tween(finalLegMs, easing = LinearEasing))

          controller.action = TuxedoCatAction.SITTING
          delay(1_400L)
        }

        else -> {
          // Cycle 4: Leap completely off-screen, disappear for ~30 seconds, then leap back onto the bar!
          val exitRight = currentX >= 0.5f
          val edgeRunX = if (exitRight) 0.92f else 0.08f
          val exitX = if (exitRight) 1.28f else -0.28f

          controller.facingRight = exitRight
          controller.action = TuxedoCatAction.WALKING
          val runOutMs = (abs(edgeRunX - currentX) * 2_800f).roundToInt().coerceIn(450, 1_500)
          controller.xFractionAnim.animateTo(edgeRunX, tween(runOutMs, easing = LinearEasing))

          controller.action = TuxedoCatAction.JUMPING
          val exitProgress = launch {
            controller.jumpProgressAnim.snapTo(0f)
            controller.jumpProgressAnim.animateTo(0.65f, tween(420, easing = LinearEasing))
          }
          val exitY = launch {
            controller.yOffsetDpAnim.animateTo(-36f, tween(420, easing = FastOutSlowInEasing))
          }
          controller.xFractionAnim.animateTo(exitX, tween(420, easing = LinearEasing))
          exitProgress.join()
          exitY.join()

          // Disappear off-screen for ~30 seconds
          controller.action = TuxedoCatAction.HIDDEN_OFFSCREEN
          delay(30_000L)

          // Reappear from either side with an energetic jump & soft landing
          val enterFromRight = Random.nextBoolean()
          val enterX = if (enterFromRight) 1.28f else -0.28f
          val comebackX = if (enterFromRight) 0.84f else 0.16f

          controller.facingRight = !enterFromRight
          controller.isBehindUx = false
          controller.xFractionAnim.snapTo(enterX)
          controller.yOffsetDpAnim.snapTo(-28f)
          controller.action = TuxedoCatAction.JUMPING

          val comebackProgress = launch {
            controller.jumpProgressAnim.snapTo(0.2f)
            controller.jumpProgressAnim.animateTo(1f, tween(540, easing = LinearEasing))
          }
          val comebackY = launch {
            controller.yOffsetDpAnim.animateTo(-42f, tween(200, easing = FastOutSlowInEasing))
            controller.yOffsetDpAnim.animateTo(0f, tween(340, easing = CubicBezierEasing(0.45f, 0f, 0.95f, 0.65f)))
          }
          controller.xFractionAnim.animateTo(comebackX, tween(540, easing = FastOutSlowInEasing))
          comebackProgress.join()
          comebackY.join()

          playLandingTouchdown()
          controller.action = TuxedoCatAction.SITTING
          delay(1_200L)
        }
      }
    }
  }
}

/**
 * Renders the animated companion pet on either [TuxedoCatLayer.BEHIND_UX] or [TuxedoCatLayer.ON_TOP_UX]
 * using either `R.drawable.cat_companion_sheet` (6x7) or `R.drawable.dog_companion_sheet` (6x10).
 * Keeps gesture handling continuously mounted on the [TuxedoCatLayer.ON_TOP_UX] slot so grabbing
 * a peeking pet never cancels mid-drag when transitioning to the front layer.
 */
@Composable
fun TuxedoCatOverlaySlot(
  controller: TuxedoCatController,
  layer: TuxedoCatLayer,
  modifier: Modifier = Modifier,
  pet: CompanionPet = CompanionPet.CAT,
) {
  if (pet == CompanionPet.NONE) return
  val drawSpriteInThisLayer = controller.action != TuxedoCatAction.HIDDEN_OFFSCREEN && when (layer) {
    TuxedoCatLayer.BEHIND_UX -> controller.isBehindUx
    TuxedoCatLayer.ON_TOP_UX -> !controller.isBehindUx
  }
  val hostGesturesInThisLayer = layer == TuxedoCatLayer.ON_TOP_UX && controller.action != TuxedoCatAction.HIDDEN_OFFSCREEN
  if (!drawSpriteInThisLayer && !hostGesturesInThisLayer) return

  val isDog = pet == CompanionPet.DOG
  val spriteSheet = ImageBitmap.imageResource(
    id = if (isDog) R.drawable.dog_companion_sheet else R.drawable.cat_companion_sheet,
  )
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val interactionSource = remember { MutableInteractionSource() }
  val petDescription = stringResource(
    if (isDog) R.string.dog_companion_content_description else R.string.cat_companion_content_description,
  )
  val spriteWidthDp = if (isDog) 62.dp else 54.dp
  val spriteHeightDp = if (isDog) 74.dp else 50.dp
  val touchHeightDp = 50.dp
  val heartCanvasHeightDp = if (isDog) 8.dp else 32.dp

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
      .height(spriteHeightDp + heartCanvasHeightDp),
  ) {
    val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val boxWidthPx = with(density) { spriteWidthDp.toPx() }
    val usableWidthPx = (maxWidthPx - boxWidthPx).coerceAtLeast(1f)
    val xPx = (controller.xFractionAnim.value * usableWidthPx).roundToInt()
    val yDp = controller.yOffsetDpAnim.value

    val tick = controller.frameTick
    val purrOffsetX = if (controller.action == TuxedoCatAction.PETTED_HAPPY && tick % 2 == 1) 1.dp else 0.dp

    // Never intercept pointer touches over the centered Publish button or outside screen bounds
    val offSafeTouchBounds = controller.xFractionAnim.value < 0f ||
      controller.xFractionAnim.value > 1f ||
      (!controller.isDragging && abs(yDp) < 16f && controller.xFractionAnim.value in 0.36f..0.64f)
    val nearCenterPublishButton = offSafeTouchBounds

    Box(
      contentAlignment = Alignment.BottomCenter,
      modifier = Modifier
        .offset { IntOffset(xPx, 0) }
        .offset(x = purrOffsetX, y = yDp.dp)
        .size(width = spriteWidthDp, height = spriteHeightDp + heartCanvasHeightDp),
    ) {
      // Floating pixel hearts above the pet when tapped/petted
      if (drawSpriteInThisLayer && heartProgress.value < 0.99f) {
        Canvas(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .size(width = 48.dp, height = 40.dp),
        ) {
          drawPixelHearts(progress = heartProgress.value)
        }
      }

      val isInteractive = hostGesturesInThisLayer && !nearCenterPublishButton

      if (drawSpriteInThisLayer) {
        val jumpProg = controller.jumpProgressAnim.value
        val landCol = controller.landingFrameCol
        val groomCol = controller.groomingFrameCol
        val dogCol = controller.dogSpecialFrameCol
        val frameCell = remember(pet, controller.action, tick, jumpProg, landCol, groomCol, dogCol) {
          if (isDog) {
            DogCompanionSprites.cellFor(
              action = controller.action,
              tick = tick,
              jumpProgress = jumpProg,
              landingCol = landCol,
              specialCol = dogCol,
            )
          } else {
            TuxedoCatSprites.cellFor(
              action = controller.action,
              tick = tick,
              jumpProgress = jumpProg,
              landingCol = landCol,
              groomingCol = groomCol,
            )
          }
        }
        val sheetCols = if (isDog) DogCompanionSprites.SHEET_COLS else TuxedoCatSprites.SHEET_COLS
        val sheetRows = if (isDog) DogCompanionSprites.SHEET_ROWS else TuxedoCatSprites.SHEET_ROWS
        val flipHorizontal = if (isDog) {
          !controller.facingRight
        } else {
          !controller.facingRight &&
            (controller.action == TuxedoCatAction.WALKING ||
              controller.action == TuxedoCatAction.JUMPING ||
              controller.action == TuxedoCatAction.FALLING ||
              controller.action == TuxedoCatAction.LANDING ||
              controller.action == TuxedoCatAction.GROOMING)
        }
        val tilt = if (controller.action == TuxedoCatAction.GRABBED) controller.dragTiltDeg else 0f

        Canvas(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .size(width = spriteWidthDp, height = spriteHeightDp)
            .testTag(if (isInteractive) "companion_sprite_canvas" else "tuxedo_cat_companion_behind"),
        ) {
          val cellW = spriteSheet.width / sheetCols
          val cellH = spriteSheet.height / sheetRows
          val srcOffset = IntOffset(frameCell.col * cellW, frameCell.row * cellH)
          val srcSize = IntSize(cellW, cellH)
          val dstSize = IntSize(
            size.width.roundToInt().coerceAtLeast(1),
            size.height.roundToInt().coerceAtLeast(1),
          )

          rotate(degrees = tilt, pivot = Offset(center.x, 4f)) {
            if (flipHorizontal) {
              scale(scaleX = -1f, scaleY = 1f, pivot = center) {
                drawImage(
                  image = spriteSheet,
                  srcOffset = srcOffset,
                  srcSize = srcSize,
                  dstOffset = IntOffset.Zero,
                  dstSize = dstSize,
                  filterQuality = FilterQuality.None,
                )
              }
            } else {
              drawImage(
                image = spriteSheet,
                srcOffset = srcOffset,
                srcSize = srcSize,
                dstOffset = IntOffset.Zero,
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
              )
            }
          }
        }
      }

      // Keep the touch/drag hitbox snug on the pet body (50.dp tall) so transparent balloon headroom
      // never blocks taps on the map above the pet and never constrains the sprite Canvas height.
      if (isInteractive) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .minimumInteractiveComponentSize()
            .size(width = spriteWidthDp, height = touchHeightDp)
            .semantics {
              contentDescription = petDescription
            }
            .pointerInput(controller, usableWidthPx, density.density) {
              detectDragGestures(
                onDragStart = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  controller.startGrab()
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  val nextX = (controller.xFractionAnim.value + dragAmount.x / usableWidthPx)
                    .coerceIn(0.02f, 0.98f)
                  val nextY = (controller.yOffsetDpAnim.value + dragAmount.y / density.density)
                    .coerceIn(-520f, 8f)
                  controller.dragTiltDeg = (dragAmount.x * 0.45f).coerceIn(-12f, 12f)
                  scope.launch {
                    controller.xFractionAnim.snapTo(nextX)
                    controller.yOffsetDpAnim.snapTo(nextY)
                  }
                },
                onDragEnd = { controller.releaseFromGrab() },
                onDragCancel = { controller.releaseFromGrab() },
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
            .testTag("tuxedo_cat_companion"),
        )
      }
    }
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

internal data class CatSpriteCell(
  val row: Int,
  val col: Int,
)

internal object TuxedoCatSprites {
  const val SHEET_COLS = 6
  const val SHEET_ROWS = 7

  const val WALK_ROW = 0
  const val JUMP_ROW = 1
  const val SLEEP_ROW = 2
  const val PETTED_ROW = 3
  const val GRABBED_ROW = 4
  const val LANDING_ROW = 5
  const val GROOMING_ROW = 6

  const val WALK_FRAME_COUNT = 6
  const val JUMP_FRAME_COUNT = 6
  const val SLEEP_FRAME_COUNT = 3
  const val PETTED_FRAME_COUNT = 6
  const val GRABBED_FRAME_COUNT = 6
  const val LANDING_FRAME_COUNT = 6
  const val GROOMING_FRAME_COUNT = 6

  fun cellFor(
    action: TuxedoCatAction,
    tick: Int,
    jumpProgress: Float = 0.5f,
    landingCol: Int = 1,
    groomingCol: Int = 0,
  ): CatSpriteCell = when (action) {
    TuxedoCatAction.WALKING -> CatSpriteCell(
      row = WALK_ROW,
      col = tick.mod(WALK_FRAME_COUNT),
    )
    TuxedoCatAction.JUMPING -> {
      val p = jumpProgress.coerceIn(0f, 1f)
      val col = when {
        p < 0.14f -> 0
        p < 0.34f -> 1
        p < 0.58f -> 2
        p < 0.78f -> 3
        p < 0.92f -> 4
        else -> 5
      }
      CatSpriteCell(row = JUMP_ROW, col = col)
    }
    TuxedoCatAction.SLEEPING -> CatSpriteCell(
      row = SLEEP_ROW,
      col = (tick / 4).mod(SLEEP_FRAME_COUNT),
    )
    TuxedoCatAction.GROOMING -> CatSpriteCell(
      row = GROOMING_ROW,
      col = groomingCol.coerceIn(0, GROOMING_FRAME_COUNT - 1),
    )
    TuxedoCatAction.PETTED_HAPPY -> CatSpriteCell(
      row = PETTED_ROW,
      col = tick.mod(PETTED_FRAME_COUNT),
    )
    TuxedoCatAction.GRABBED -> CatSpriteCell(
      row = GRABBED_ROW,
      col = tick.mod(GRABBED_FRAME_COUNT),
    )
    TuxedoCatAction.FALLING -> CatSpriteCell(
      row = LANDING_ROW,
      col = 0,
    )
    TuxedoCatAction.LANDING -> CatSpriteCell(
      row = LANDING_ROW,
      col = landingCol.coerceIn(1, LANDING_FRAME_COUNT - 1),
    )
    TuxedoCatAction.SITTING,
    TuxedoCatAction.PEEKING,
    TuxedoCatAction.LAYING_DOWN,
    TuxedoCatAction.SCRATCHING,
    TuxedoCatAction.DIGGING_BONE,
    TuxedoCatAction.HIDDEN_OFFSCREEN,
    -> CatSpriteCell(row = LANDING_ROW, col = 5)
  }
}
