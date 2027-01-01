package com.meowvoice.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 画面の見本の SVG と同じ形のアイコン（24×24） */
object Icons {
    private fun stroke(vararg paths: String, width: Float = 2f) = build(paths, fill = false, width)

    private fun fill(vararg paths: String) = build(paths, fill = true, 0f)

    private fun build(paths: Array<out String>, fill: Boolean, width: Float): ImageVector {
        val builder = ImageVector.Builder("icon", 24.dp, 24.dp, 24f, 24f)
        for (d in paths) {
            builder.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = if (fill) SolidColor(Color.Black) else null,
                stroke = if (fill) null else SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r} ${cy}a$r $r 0 1 0 ${r * 2} 0a$r $r 0 1 0 ${-r * 2} 0"

    val search = stroke(circle(11f, 11f, 6.5f), "M16 16l4 4")
    val settings = stroke("M4 8h9M17 8h3M4 16h3M11 16h9", circle(15f, 8f, 2.2f), circle(9f, 16f, 2.2f))
    val play = fill("M7 5l12 7-12 7z")
    val stop = fill("M8 5h8a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z")
    val mic = stroke("M12 3a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5 11a7 7 0 0 0 14 0M12 18v3")
    val alarm = stroke(circle(12f, 13f, 8f), "M12 9v4l3 2M3 5l3-3M21 5l-3-3", width = 1.8f)
    val back = stroke("M15 5l-7 7 7 7")
    val add = stroke("M12 5v14M5 12h14")
    val chevron = stroke("M9 5l7 7-7 7")
    val download = stroke("M12 3v12M7 11l5 5 5-5M5 21h14", width = 1.8f)
    val share = stroke("M12 15V3M8 7l4-4 4 4M5 12v8h14v-8")
    val delete = stroke("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val close = stroke("M6 6l12 12M18 6L6 18")

    /** 設定画面のいちばん下の猫。アプリのアイコン（ic_launcher_foreground.xml）から地の丸を除いた絵 */
    fun cat(body: Color): ImageVector = ImageVector.Builder(
        name = "cat", defaultWidth = 34.dp, defaultHeight = 38.dp, viewportWidth = 56f, viewportHeight = 62f,
    ).addGroup(translationX = -26f, translationY = -22f)
        .addPath(
            pathData = addPathNodes(
                "M34,44L38,26L51,38ZM57,38L70,26L74,44ZM38,37H70A8,8 0,0 1,78 45V72A8,8 0,0 1,70 80H38A8,8 0,0 1,30 72V45A8,8 0,0 1,38 37Z",
            ),
            fill = SolidColor(body),
        )
        .addPath(
            pathData = addPathNodes(
                "M40.6,55a3.4,3.4 0,1 0,6.8 0a3.4,3.4 0,1 0,-6.8 0ZM60.6,55a3.4,3.4 0,1 0,6.8 0a3.4,3.4 0,1 0,-6.8 0Z",
            ),
            fill = SolidColor(Color.White),
        )
        .addPath(
            pathData = addPathNodes("M50,61q2,3.4 4,0q2,3.4 4,0"),
            stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round,
        )
        .addPath(
            pathData = addPathNodes("M33,59.5L40,60.5M33.5,64.5L40,63.5M75,59.5L68,60.5M74.5,64.5L68,63.5"),
            stroke = SolidColor(Color.White), strokeAlpha = 0.55f, strokeLineWidth = 1.4f, strokeLineCap = StrokeCap.Round,
        )
        .clearGroup()
        .build()
}
