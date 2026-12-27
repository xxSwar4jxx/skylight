package app.skylight

import android.graphics.Canvas
import android.graphics.Paint

/** Pixel pets on the bar, drawn as dots like the desktop animals. */
object Pet {
    val ALL = listOf("Capybara", "Fox", "Owl", "Cat", "Dog", "Panda", "Pig", "Red panda", "Penguin", "Bear", "Otter")

    fun draw(c: Canvas, name: String, cx: Float, cy: Float, dot: Float, frame: Int) {
        val grid = grid(name)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rows = grid.size
        val cols = grid[0].length
        val left = cx - cols * dot / 2f
        val top = cy - rows * dot / 2f + if (frame % 2 == 0) 0f else -dot * 0.4f
        for (y in grid.indices) {
            for (x in grid[y].indices) {
                val ink = ink(grid[y][x]) ?: continue
                paint.color = ink
                c.drawRect(left + x * dot, top + y * dot, left + (x + 1) * dot, top + (y + 1) * dot, paint)
            }
        }
    }

    private fun ink(ch: Char): Int? = when (ch) {
        'k' -> 0xFF43293A.toInt()
        'b' -> 0xFF8B5A3C.toInt()
        'f' -> 0xFFE08A3C.toInt()
        'w' -> 0xFFF4F0EA.toInt()
        'p' -> 0xFFFF9A9F.toInt()
        'e' -> 0xFF2A1822.toInt()
        'g' -> 0xFF7A8A78.toInt()
        'n' -> 0xFF3A3A42.toInt()
        else -> null
    }

    private fun grid(name: String): Array<String> = when (name) {
        "Fox" -> arrayOf(
            "....................",
            "....k..........k....",
            "...kfk........kfk...",
            "...kffkkkkkkkkffk...",
            "...kffffffffffffk...",
            "...kffeffffffeffk...",
            "...kffffppppffffk...",
            "....kffffffffffk....",
            ".....kkffffffkk.....",
            "......kffffffk......",
            "......kk....kk......",
            "....................",
        )
        "Cat" -> CAT
        "Panda" -> PANDA
        "Red panda" -> REDPANDA
        "Penguin" -> PENGUIN
        "Owl" -> OWL
        "Dog" -> DOG
        "Pig" -> PIG
        "Bear" -> BEAR
        "Otter" -> OTTER
        else -> CAPY
    }

    private val CAPY = arrayOf(
        "....................",
        "......kkkkkkkk......",
        "....kkbbbbbbbbkk....",
        "...kbbbbbbbbbbbbk...",
        "...kbbebbbbbbebbk...",
        "...kbbbbbppbbbbbk...",
        "...kbbbbbbbbbbbbk...",
        "....kbbbbbbbbbbk....",
        ".....kkbbbbbbkk.....",
        "......kbbbbbbk......",
        "......kk....kk......",
        "....................",
    )
    private val FOX = arrayOf(
        "....................",
        "....k..........k....",
        "...kfk........kfk...",
        "...kffkkkkkkkkffk...",
        "...kffffffffffffk...",
        "...kffeFFFFFFeffk...".replace('F', 'f'),
        "...kffffppppffffk...",
        "....kffffffffffk....",
        ".....kkffffffkk.....",
        "......kffffffk......",
        "......kk....kk......",
        "....................",
    )
    private val CAT = arrayOf(
        "....................",
        "....k..........k....",
        "...kgk........kgk...",
        "...kggkkkkkkkkggk...",
        "...kggggggggggggk...",
        "...kggeggggggeggk...",
        "...kggggppppggggk...",
        "....kggggggggggk....",
        ".....kkggggggkk.....",
        "......kggggggk......",
        "......kk....kk......",
        "....................",
    )
    private val PANDA = arrayOf(
        "....................",
        "....kk........kk....",
        "...kwwkkkkkkkkwk....",
        "...kwwwwwwwwwwwwk...",
        "...kwweewwwweewwk...",
        "...kwwwwppppwwwwk...",
        "....kwwwwwwwwwwk....",
        ".....kkwwwwwwkk.....",
        "......kwwwwwwk......",
        "......kk....kk......",
        "....................",
        "....................",
    )
    private val PENGUIN = arrayOf(
        "....................",
        "......kkkkkkkk......",
        "....kknnnnnnnnkk....",
        "...knnnnnnnnnnnnk...",
        "...knneennnneennk...",
        "...knnnnwwwwwnnnk...",
        "...knnnwwwwwwwnnk...",
        "....knnnwwwwwnnk....",
        ".....kknnnnnnkk.....",
        "......knnnnnnk......",
        "......kk....kk......",
        "....................",
    )
    private val OWL = arrayOf(
        "....................",
        "....kk........kk....",
        "...kbbkkkkkkkbbk....",
        "...kbbbbbbbbbbbbk...",
        "...kbbwwbbbbwwbbk...",
        "...kbbwebbbbewbbk...",
        "...kbbbbbppbbbbbk...",
        "....kbbbbbbbbbbk....",
        ".....kkbbbbbbkk.....",
        "......kbbbbbbk......",
        "......kk....kk......",
        "....................",
    )
    private val DOG = arrayOf(
        "....................",
        "...kk..........kk...",
        "...kbk........kbk...",
        "...kbbkkkkkkkkbbk...",
        "...kbbbbbbbbbbbbk...",
        "...kbbebbbbbbebbk...",
        "...kbbbbbppbbbbbk...",
        "....kbbbbbbbbbbk....",
        ".....kkbbbbbbkk.....",
        "......kbbbbbbk......",
        "......kk....kk......",
        "....................",
    )
    private val PIG = arrayOf(
        "....................",
        "......kkkkkkkk......",
        "....kkppppppppkk....",
        "...kppppppppppppk...",
        "...kppeppppppeppk...",
        "...kppppppppppppk...",
        "...kppppppppppppk...",
        "....kppppppppppk....",
        ".....kkppppppkk.....",
        "......kppppppk......",
        "......kk....kk......",
        "....................",
    )
    private val BEAR = arrayOf(
        "....................",
        "....kk........kk....",
        "...kbbkkkkkkkbbk....",
        "...kbbbbbbbbbbbbk...",
        "...kbbebbbbbbebbk...",
        "...kbbbbbppbbbbbk...",
        "...kbbbbbbbbbbbbk...",
        "....kbbbbbbbbbbk....",
        ".....kkbbbbbbkk.....",
        "......kbbbbbbk......",
        "......kk....kk......",
        "....................",
    )
    private val OTTER = arrayOf(
        "....................",
        "......kkkkkkkk......",
        "....kkbbbbbbbbkk....",
        "...kbbbbbbbbbbbbk...",
        "...kbbebbbbbbebbk...",
        "...kbbbbwwwwbbbbk...",
        "...kbbbbbbbbbbbbk...",
        "....kbbbbbbbbbbk....",
        ".....kkbbbbbbkk.....",
        "......kbbbbbbk......",
        "......kk....kk......",
        "....................",
    )
    private val REDPANDA = arrayOf(
        "....................",
        "....kk........kk....",
        "...kffkkkkkkkkffk...",
        "...kffffffffffffk...",
        "...kffeeffffeeffk...",
        "...kffffwwwwffffk...",
        "....kffffffffffk....",
        ".....kkffffffkk.....",
        "......kffffffk......",
        "......kk....kk......",
        "....................",
        "....................",
    )
}
