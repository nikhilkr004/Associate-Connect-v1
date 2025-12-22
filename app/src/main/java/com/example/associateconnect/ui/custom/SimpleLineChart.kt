package com.example.associateconnect.ui.custom

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

class SimpleLineChart @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CAF50") // Green
        style = Paint.Style.STROKE
        strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E0E0E0")
        strokeWidth = 2f
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9E9E9E")
        textSize = 30f
        textAlign = Paint.Align.CENTER
    }

    private var dataPoints: List<Float> = emptyList()
    private var xLabels: List<String> = emptyList()

    fun setData(values: List<Float>, labels: List<String>) {
        this.dataPoints = values
        this.xLabels = labels
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (dataPoints.isEmpty()) {
            val text = "No data available"
            canvas.drawText(text, width / 2f, height / 2f, textPaint)
            return
        }

        val padding = 60f
        val graphWidth = width - (padding * 2)
        val graphHeight = height - (padding * 2) - 40f // Leave space for text

        val maxValue = dataPoints.maxOrNull() ?: 100f
        val topY = if (maxValue == 0f) 100f else maxValue * 1.2f // Add 20% top padding

        val path = Path()
        val fillPath = Path()
        
        val stepX = graphWidth / max(1, dataPoints.size - 1)

        // Calculate points
        val points = dataPoints.mapIndexed { index, value ->
            val x = padding + (index * stepX)
            val y = padding + graphHeight - ((value / topY) * graphHeight)
            Pair(x, y)
        }

        // Draw Path (Cubic Bezier or Linear)
        if (points.isNotEmpty()) {
            path.moveTo(points[0].first, points[0].second)
            fillPath.moveTo(points[0].first, padding + graphHeight) // Bottom left
            fillPath.lineTo(points[0].first, points[0].second)

            for (i in 0 until points.size - 1) {
                val p1 = points[i]
                val p2 = points[i + 1]
                
                // Average for control points (Simple smoothing)
                val cx1 = (p1.first + p2.first) / 2
                val cy1 = p1.second
                val cx2 = (p1.first + p2.first) / 2
                val cy2 = p2.second

                path.cubicTo(cx1, cy1, cx2, cy2, p2.first, p2.second)
                fillPath.cubicTo(cx1, cy1, cx2, cy2, p2.first, p2.second)
            }
            
            // Close fill path
            val last = points.last()
            fillPath.lineTo(last.first, padding + graphHeight)
            fillPath.close()

            // Draw Gradient Fill
            val gradient = LinearGradient(0f, 0f, 0f, height.toFloat(),
                Color.parseColor("#404CAF50"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            fillPaint.shader = gradient
            canvas.drawPath(fillPath, fillPaint)

            // Draw Line
            canvas.drawPath(path, linePaint)
        }

        // Draw Labels (Bottom)
        if (xLabels.isNotEmpty()) {
            val labelStepX = graphWidth / max(1, xLabels.size - 1)
            xLabels.forEachIndexed { index, label ->
                val x = padding + (index * labelStepX)
                val y = height - 10f
                canvas.drawText(label, x, y, textPaint)
            }
        }
        
        // Draw Axis Line (Bottom)
        canvas.drawLine(padding, padding + graphHeight, width - padding, padding + graphHeight, axisPaint)
    }
}
