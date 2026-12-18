package com.example.ui.components

internal object DogCompanionSprites {
  const val SHEET_COLS = 6
  const val SHEET_ROWS = 10

  const val RUN_ROW = 0
  const val WALK_ROW = 1
  const val WAG_ROW = 2
  const val SIT_ROW = 3
  const val SLEEP_ROW = 4
  const val SCRATCH_ROW = 5
  const val DIG_BONE_ROW = 6
  const val GRABBED_ROW = 7
  const val BALLOON_FALL_ROW = 8
  const val POP_LANDING_ROW = 9

  const val RUN_FRAME_COUNT = 6
  const val WALK_FRAME_COUNT = 6
  const val WAG_FRAME_COUNT = 5
  const val SIT_FRAME_COUNT = 4
  const val SLEEP_FRAME_COUNT = 6
  const val SCRATCH_FRAME_COUNT = 5
  const val DIG_BONE_FRAME_COUNT = 6
  const val GRABBED_FRAME_COUNT = 6
  const val BALLOON_FALL_FRAME_COUNT = 6
  const val POP_LANDING_FRAME_COUNT = 6

  // Frames 1..3 hold dangling mid-air poses while lifted; frames 0 and 5 are ground transitions.
  private val grabbedDangleCycle = listOf(1, 2, 3, 2)

  fun cellFor(
    action: TuxedoCatAction,
    tick: Int,
    jumpProgress: Float = 0.5f,
    landingCol: Int = 0,
    specialCol: Int = 0,
  ): CatSpriteCell = when (action) {
    TuxedoCatAction.WALKING -> CatSpriteCell(
      row = WALK_ROW,
      col = tick.mod(WALK_FRAME_COUNT),
    )
    TuxedoCatAction.JUMPING -> {
      val p = jumpProgress.coerceIn(0f, 1f)
      val col = when {
        p < 0.16f -> 0
        p < 0.34f -> 1
        p < 0.52f -> 2
        p < 0.70f -> 3
        p < 0.86f -> 4
        else -> 5
      }
      CatSpriteCell(row = RUN_ROW, col = col)
    }
    TuxedoCatAction.LAYING_DOWN -> CatSpriteCell(
      row = SLEEP_ROW,
      col = specialCol.coerceIn(0, 3),
    )
    TuxedoCatAction.SLEEPING -> CatSpriteCell(
      row = SLEEP_ROW,
      col = 4 + (tick / 5).mod(2),
    )
    TuxedoCatAction.SCRATCHING -> CatSpriteCell(
      row = SCRATCH_ROW,
      col = specialCol.coerceIn(0, SCRATCH_FRAME_COUNT - 1),
    )
    TuxedoCatAction.DIGGING_BONE -> CatSpriteCell(
      row = DIG_BONE_ROW,
      col = specialCol.coerceIn(0, DIG_BONE_FRAME_COUNT - 1),
    )
    TuxedoCatAction.GROOMING -> CatSpriteCell(
      row = WAG_ROW,
      col = tick.mod(WAG_FRAME_COUNT),
    )
    TuxedoCatAction.PETTED_HAPPY,
    TuxedoCatAction.PEEKING,
    -> CatSpriteCell(
      row = WAG_ROW,
      col = tick.mod(WAG_FRAME_COUNT),
    )
    TuxedoCatAction.SITTING -> CatSpriteCell(
      row = SIT_ROW,
      col = 2 + (tick / 4).mod(2),
    )
    TuxedoCatAction.GRABBED -> CatSpriteCell(
      row = GRABBED_ROW,
      col = grabbedDangleCycle[tick.mod(grabbedDangleCycle.size)],
    )
    TuxedoCatAction.FALLING -> CatSpriteCell(
      row = BALLOON_FALL_ROW,
      col = tick.mod(BALLOON_FALL_FRAME_COUNT),
    )
    TuxedoCatAction.LANDING -> CatSpriteCell(
      row = POP_LANDING_ROW,
      col = landingCol.coerceIn(0, POP_LANDING_FRAME_COUNT - 1),
    )
    TuxedoCatAction.HIDDEN_OFFSCREEN -> CatSpriteCell(row = SIT_ROW, col = 3)
  }
}
