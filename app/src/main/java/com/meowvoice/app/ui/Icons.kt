package com.meowvoice.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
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
}

/** 塗りの猫の顔。形は Meow Note と同じ */
@Composable
fun CatFace(color: Color, size: Dp = 24.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            // 左耳 → 頭のてっぺん → 右耳 → 頬 → あご
            moveTo(w * 0.14f, h * 0.18f)
            lineTo(w * 0.38f, h * 0.34f)
            quadraticTo(w * 0.5f, h * 0.30f, w * 0.62f, h * 0.34f)
            lineTo(w * 0.86f, h * 0.18f)
            lineTo(w * 0.86f, h * 0.56f)
            quadraticTo(w * 0.86f, h * 0.86f, w * 0.5f, h * 0.86f)
            quadraticTo(w * 0.14f, h * 0.86f, w * 0.14f, h * 0.56f)
            close()
        }
        drawPath(path, color)
        val eye = Color.White.copy(alpha = 0.9f)
        drawCircle(eye, radius = w * 0.045f, center = Offset(w * 0.38f, h * 0.58f))
        drawCircle(eye, radius = w * 0.045f, center = Offset(w * 0.62f, h * 0.58f))
    }
}
