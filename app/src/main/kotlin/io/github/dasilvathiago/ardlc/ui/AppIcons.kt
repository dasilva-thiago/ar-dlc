package io.github.dasilvathiago.ardlc.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Ícones que não estão no material-icons-core. Mesma grade de 24 dp e traço de 2 dp. */
object AppIcons {
    val Minus: ImageVector = ImageVector.Builder("Minus", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5f, 11f)
            horizontalLineTo(19f)
            verticalLineTo(13f)
            horizontalLineTo(5f)
            close()
        }
    }.build()

    /** Mesmo floco de neve do bloco das Configurações rápidas (res/drawable/ic_tile_cool.xml). */
    val Snowflake: ImageVector = ImageVector.Builder("Snowflake", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 2f); verticalLineTo(22f)
            moveTo(3.34f, 7f); lineTo(20.66f, 17f)
            moveTo(3.34f, 17f); lineTo(20.66f, 7f)
            moveTo(9f, 3.5f); lineTo(12f, 6f); lineTo(15f, 3.5f)
            moveTo(9f, 20.5f); lineTo(12f, 18f); lineTo(15f, 20.5f)
        }
    }.build()
}
