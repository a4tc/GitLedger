package com.gitledger.app.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GitLedgerLogo(
    size: Dp = 28.dp,
    color: Color = Color(0xFFF4F4F5),
    strokeWidth: Dp = 1.dp,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val scaleX = this.size.width / 28f
                val scaleY = this.size.height / 28f
                val unitScale = (scaleX + scaleY) * 0.5f
                val strokePx = strokeWidth.toPx()
                val stroke = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Miter
                )
                val line1Start = Offset(7.5f * scaleX, 4.5f * scaleY)
                val line1End = Offset(7.5f * scaleX, 7.1f * scaleY)
                val line2Start = Offset(7.5f * scaleX, 11.9f * scaleY)
                val line2End = Offset(7.5f * scaleX, 23.5f * scaleY)
                val line3Start = Offset(20.5f * scaleX, 4.5f * scaleY)
                val line3End = Offset(20.5f * scaleX, 16.1f * scaleY)
                val line4Start = Offset(20.5f * scaleX, 20.9f * scaleY)
                val line4End = Offset(20.5f * scaleX, 23.5f * scaleY)
                val diagonalStart = Offset(9.47f * scaleX, 10.87f * scaleY)
                val diagonalEnd = Offset(18.53f * scaleX, 17.13f * scaleY)
                val topNodeCenter = Offset(7.5f * scaleX, 9.5f * scaleY)
                val bottomNodeCenter = Offset(20.5f * scaleX, 18.5f * scaleY)
                val nodeRadius = 2.4f * unitScale

                onDrawBehind {
                    drawLine(color = color, start = line1Start, end = line1End, strokeWidth = strokePx, cap = StrokeCap.Round)
                    drawLine(color = color, start = line2Start, end = line2End, strokeWidth = strokePx, cap = StrokeCap.Round)
                    drawLine(color = color, start = line3Start, end = line3End, strokeWidth = strokePx, cap = StrokeCap.Round)
                    drawLine(color = color, start = line4Start, end = line4End, strokeWidth = strokePx, cap = StrokeCap.Round)
                    drawLine(color = color, start = diagonalStart, end = diagonalEnd, strokeWidth = strokePx, cap = StrokeCap.Round)
                    drawCircle(color = color, radius = nodeRadius, center = topNodeCenter, style = stroke)
                    drawCircle(color = color, radius = nodeRadius, center = bottomNodeCenter, style = stroke)
                }
            }
    )
}
