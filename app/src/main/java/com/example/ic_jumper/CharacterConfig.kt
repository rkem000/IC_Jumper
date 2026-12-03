package com.example.ic_jumper

class AnimSpec(
    val resName: String,
    val frames: Int,
    val columns: Int = frames,
    val rows: Int = 1,
    val start: Int = 0,
    val fps: Float = 10f,
    val loop: Boolean = true,
    val alignFeet: Boolean = true
)

class CharacterSpec(
    val staticName: String,
    val idle: AnimSpec? = null,
    val jump: AnimSpec? = null,
    val fall: AnimSpec? = null
)

object CharacterConfig {

    private const val SHEET1 = "player1_jump"
    private const val SHEET2 = "player2_jump"

    val list = listOf(
        CharacterSpec(
            staticName = "player1",
            idle = AnimSpec(SHEET1, frames = 5, columns = 5, rows = 5, start = 20, fps = 6f),
            jump = AnimSpec(SHEET1, frames = 9, columns = 5, rows = 5, start = 0, fps = 16f, loop = false),
            fall = AnimSpec(SHEET1, frames = 2, columns = 5, rows = 5, start = 9, fps = 6f, loop = false)
        ),
        CharacterSpec(
            staticName = "player2",
            idle = AnimSpec(SHEET2, frames = 5, columns = 5, rows = 5, start = 20, fps = 6f),
            jump = AnimSpec(SHEET2, frames = 9, columns = 5, rows = 5, start = 0, fps = 16f, loop = false),
            fall = AnimSpec(SHEET2, frames = 2, columns = 5, rows = 5, start = 9, fps = 6f, loop = false)
        )
    )
}
