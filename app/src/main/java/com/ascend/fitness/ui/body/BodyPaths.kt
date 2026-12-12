package com.ascend.fitness.ui.body

import com.ascend.fitness.domain.Muscle

/**
 * Anatomical body model, front and back. Coordinates live in a 200×410
 * box; every shape is drawn for the viewer's left half and mirrored about
 * x = 100. Only absolute M/L/C/Q/Z commands are used so mirroring is a
 * simple x → 200 − x on each coordinate pair.
 */
object BodyPaths {
    const val WIDTH = 200f
    const val HEIGHT = 410f

    const val SILHOUETTE =
        "M 101 44 L 91 44 L 90 56 C 84 62 72 64 64 67 C 50 68 42 78 42 92 C 41 104 41 112 42 120 " +
            "C 40 132 38 144 38 150 C 34 166 32 186 34 206 C 30 216 30 232 34 242 C 38 248 46 246 47 238 " +
            "C 48 226 48 216 46 208 C 50 192 54 176 58 160 C 60 152 61 146 60 140 C 61 128 62 116 62 104 " +
            "C 66 120 69 140 71 160 C 72 172 70 186 67 198 C 62 218 61 244 64 264 C 67 282 72 296 75 306 " +
            "C 71 322 70 340 74 358 C 77 370 79 378 79 384 C 74 390 70 396 72 400 L 92 400 " +
            "C 93 394 91 388 89 383 C 89 372 92 358 93 342 C 94 328 92 316 89 306 C 92 290 94 270 95 252 " +
            "C 96 236 98 222 101 216 Z"

    val FRONT: Map<Muscle, List<String>> = mapOf(
        Muscle.TRAPS to listOf("M 91 51 Q 86 60 67 67 L 73 71 Q 86 68 93 64 Z"),
        Muscle.SIDE_DELTS to listOf("M 62 67 C 52 67 44 75 43 89 C 42 98 46 106 50 110 C 50 96 52 80 62 67 Z"),
        Muscle.FRONT_DELTS to listOf("M 63 67 C 53 80 51 96 51 110 C 56 104 60 96 63 88 C 65 80 68 73 71 68 Z"),
        Muscle.CHEST to listOf(
            "M 98.5 72 L 98.5 116 C 90 120 76 118 67 107 C 64 103 63 99 64 94 C 66 84 68 76 72 70 C 80 70 90 70 98.5 72 Z",
        ),
        Muscle.BICEPS to listOf(
            "M 50 110 C 45 118 44 130 45 140 C 46 147 49 150 53 150 C 57 148 59 140 59 129 C 59 119 58 112 56 107 Z",
        ),
        Muscle.FOREARMS to listOf(
            "M 42 152 C 38 162 36 177 36 192 C 36 198 37 203 39 206 L 45 206 C 48 194 52 180 55 166 C 57 158 58 153 56 151 C 52 154 46 154 42 152 Z",
        ),
        Muscle.ABS to listOf(
            "M 88.5 121 L 98.5 119.5 L 98.5 135 L 88 136 Z",
            "M 88 138 L 98.5 137.5 L 98.5 152 L 88 152.5 Z",
            "M 88 154.5 L 98.5 154 L 98.5 169 L 88.5 169.5 Z",
            "M 88.5 171.5 L 98.5 171 L 98.5 203 C 94 201 90 194 88.5 186 Z",
        ),
        Muscle.OBLIQUES to listOf(
            "M 68 111 C 73 117 80 120 86 122 L 86 186 C 85 191 83 195 81 198 C 76 190 73 180 72 168 C 71 150 70 128 67 113 Z",
        ),
        Muscle.QUADS to listOf(
            "M 72 199 C 64 212 61 234 63 254 C 65 272 71 288 77 301 C 80 292 82 280 84 268 C 86 250 86 230 84 214 C 82 206 78 201 72 199 Z",
            "M 85 262 C 89 270 92 280 92 290 C 92 298 88 304 83 304 C 80 302 79 299 79 297 C 82 287 84 275 85 262 Z",
        ),
        Muscle.ADDUCTORS to listOf("M 86 211 C 90 213 95 216 98 220 C 97 232 94 246 90 262 C 87 250 86 234 85.5 222 Z"),
        Muscle.CALVES to listOf(
            "M 88 312 C 93 322 94 336 91 352 C 89 344 87 330 86 316 Z",
            "M 76 312 C 72 324 72 340 76 354 C 77 342 78 328 79 314 Z",
        ),
    )

    val FRONT_DETAILS = listOf("M 80 312 C 82 330 84 350 84 376 L 87 376 C 87 352 87 332 85 312 Z")

    val BACK: Map<Muscle, List<String>> = mapOf(
        Muscle.TRAPS to listOf(
            "M 98.5 45 L 98.5 86 C 91 84 82 78 74 72 C 70 70 67 69 64 68 C 73 64 82 58 89 51 C 92 47 95 45 98.5 45 Z",
        ),
        Muscle.UPPER_BACK to listOf(
            "M 98.5 89 C 91 88 83 84 75 77 C 79 87 84 97 88 109 C 92 122 95 135 98.5 148 Z",
            "M 73 79 C 67 84 64 91 64 100 C 66 108 72 113 80 115 C 84 112 86 108 86 104 C 84 96 79 87 73 79 Z",
        ),
        Muscle.SIDE_DELTS to listOf("M 63 67 C 52 67 44 75 43 89 C 42 97 44 104 47 108 C 46 96 48 84 54 76 C 57 72 60 69 63 67 Z"),
        Muscle.REAR_DELTS to listOf("M 64 69 C 56 74 50 84 49 96 C 49 101 50 104 51 106 C 57 100 62 92 66 84 C 68 80 70 76 71 73 Z"),
        Muscle.TRICEPS to listOf(
            "M 48 110 C 44 119 43 131 45 142 C 47 148 51 151 55 149 C 58 145 60 136 60 125 C 60 116 58 109 55 105 C 53 108 50 109 48 110 Z",
        ),
        Muscle.FOREARMS to listOf(
            "M 42 152 C 38 162 36 177 36 192 C 36 198 37 203 39 206 L 45 206 C 48 194 52 180 55 166 C 57 158 58 153 56 151 C 52 154 46 154 42 152 Z",
        ),
        Muscle.LATS to listOf(
            "M 64 104 C 70 113 79 118 87 118 C 91 128 95 140 97 151 C 95 160 91 168 86 175 C 81 177 77 176 75 172 C 73 156 69 132 65 110 Z",
        ),
        Muscle.LOWER_BACK to listOf(
            "M 98.5 155 L 98.5 203 C 93 203 89 199 87.5 193 C 86 182 86.5 168 89.5 160 C 92.5 162 96 160 98.5 155 Z",
        ),
        Muscle.OBLIQUES to listOf("M 75 174 C 77 181 81 186 86 189 C 84 195 80 199 74 201 C 72 192 72 182 75 174 Z"),
        Muscle.GLUTES to listOf(
            "M 98.5 205 C 90 203 80 205 73 210 C 67 216 65 226 67 235 C 71 244 80 249 90 248 C 95 247 98.5 243 98.5 239 Z",
            "M 73 202 C 68 205 66 211 67 218 C 72 212 80 207 87 204 C 83 201 78 200 73 202 Z",
        ),
        Muscle.HAMSTRINGS to listOf(
            "M 68 247 C 65 262 65 280 71 299 L 79 303 C 81 289 83 272 83 256 C 81 251 76 248 68 247 Z",
            "M 85 252 C 87 268 89 286 87 302 L 82 304 C 84 290 85 270 84 255 Z",
        ),
        Muscle.ADDUCTORS to listOf("M 90 250 C 95 251 98 254 98.5 258 C 97 270 94 282 90 290 C 88 278 87.5 264 88 252 Z"),
        Muscle.CALVES to listOf(
            "M 76 309 C 72 319 71 333 74 345 C 76 351 80 351 82 347 C 82 335 82 321 80 311 Z",
            "M 83 309 C 89 313 92 323 92 335 C 92 347 88 355 84.5 353 C 84.5 341 84.5 323 83 309 Z",
            "M 76 352 C 78 363 80 372 81.5 380 L 88 380 C 88 370 89.5 360 90 351 C 86 357 80 357 76 352 Z",
        ),
    )
}

/** Minimal parser for the absolute-command subset used above. */
object SvgPath {
    sealed interface Cmd
    data class Move(val x: Float, val y: Float) : Cmd
    data class Line(val x: Float, val y: Float) : Cmd
    data class Quad(val x1: Float, val y1: Float, val x: Float, val y: Float) : Cmd
    data class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : Cmd
    data object Close : Cmd

    fun parse(d: String, mirror: Boolean = false, width: Float = BodyPaths.WIDTH): List<Cmd> {
        val tokens = d.trim().split(Regex("[\\s,]+"))
        val out = ArrayList<Cmd>()
        var i = 0
        fun x(): Float = tokens[i++].toFloat().let { if (mirror) width - it else it }
        fun y(): Float = tokens[i++].toFloat()
        var cmd = 'M'
        while (i < tokens.size) {
            val t = tokens[i]
            if (t.length == 1 && t[0].isLetter()) { cmd = t[0]; i++; if (cmd == 'Z' || cmd == 'z') { out += Close; continue } }
            when (cmd) {
                'M' -> { out += Move(x(), y()); cmd = 'L' }
                'L' -> out += Line(x(), y())
                'Q' -> out += Quad(x(), y(), x(), y())
                'C' -> out += Cubic(x(), y(), x(), y(), x(), y())
                else -> error("Unsupported path command $cmd")
            }
        }
        return out
    }
}
