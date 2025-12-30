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
    
    // Animation
    private var currentDataPoints: MutableList<Float> = mutableListOf()
    private var animator: android.animation.ValueAnimator? = null
    private var progress: Float = 1f 

    fun setData(values: List<Float>, labels: List<String>) {
        if (values.isEmpty()) {
            this.dataPoints = emptyList()
            this.xLabels = emptyList()
            invalidate()
            return
        }

        // If simple first load or size mismatch, just reset
        if (currentDataPoints.isEmpty() || currentDataPoints.size != values.size) {
            this.dataPoints = values
            this.xLabels = labels
            this.currentDataPoints = values.toMutableList()
            animateGraph()
        } else {
             // Animate from old to new
             animateChanges(values, labels)
        }
    }
    
    private fun animateGraph() {
        animator?.cancel()
        animator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { 
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
    
    private fun animateChanges(newValues: List<Float>, newLabels: List<String>) {
         val oldValues = ArrayList(currentDataPoints)
         this.dataPoints = newValues
         this.xLabels = newLabels
         
         animator?.cancel()
         animator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 800
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { valueAnimator ->
                val fraction = valueAnimator.animatedValue as Float
                for (i in newValues.indices) {
                    val start = oldValues.getOrElse(i) { 0f }
                    val end = newValues[i]
                    currentDataPoints[i] = start + (end - start) * fraction
                }
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Use currentDataPoints for drawing if animating, or dataPoints if static/progress logic used
        // Actually, animateChanges updates currentDataPoints. 
        // But animateGraph uses 'progress' to draw partial path.
        // Let's unify: 'currentDataPoints' holds the values TO DRAW.
        // For animateGraph (revealing), we can just scale Y or clip.
        // Let's keep it simple: animateChanges interpolates values. animateGraph reveals.
        
        val pointsToDraw = if (currentDataPoints.isNotEmpty()) currentDataPoints else dataPoints

        if (pointsToDraw.isEmpty()) {
            val text = "No data available"
            canvas.drawText(text, width / 2f, height / 2f, textPaint)
            return
        }

        val padding = 60f
        val graphWidth = width - (padding * 2)
        val graphHeight = height - (padding * 2) - 40f // Leave space for text

        val maxValue = pointsToDraw.maxOrNull() ?: 100f
        val topY = if (maxValue == 0f) 100f else maxValue * 1.2f

        val path = Path()
        val fillPath = Path()
        
        val stepX = graphWidth / max(1, pointsToDraw.size - 1)
        
        // Calculate points
        val points = pointsToDraw.mapIndexed { index, value ->
            val x = padding + (index * stepX)
            val y = padding + graphHeight - ((value / topY) * graphHeight)
            Pair(x, y)
        }

        if (points.isNotEmpty()) {
            path.moveTo(points[0].first, points[0].second)
            fillPath.moveTo(points[0].first, padding + graphHeight) 
            fillPath.lineTo(points[0].first, points[0].second)

            for (i in 0 until points.size - 1) {
                val p1 = points[i]
                val p2 = points[i + 1]
                
                val cx1 = (p1.first + p2.first) / 2
                val cy1 = p1.second
                val cx2 = (p1.first + p2.first) / 2
                val cy2 = p2.second

                path.cubicTo(cx1, cy1, cx2, cy2, p2.first, p2.second)
                fillPath.cubicTo(cx1, cy1, cx2, cy2, p2.first, p2.second)
            }
            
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

            // Draw Dots and Values
            points.forEachIndexed { index, point ->
                 val value = pointsToDraw[index]
                 fillPaint.shader = null
                 fillPaint.color = Color.WHITE
                 canvas.drawCircle(point.first, point.second, 8f, fillPaint)
                 canvas.drawCircle(point.first, point.second, 8f, linePaint) 
                 
                 // Value Text
                 if (dataPoints.size < 15) { // Only show if not too crowded
                     val originalTextSize = textPaint.textSize
                     textPaint.textSize = 24f
                     canvas.drawText(value.toInt().toString(), point.first, point.second - 20f, textPaint)
                     textPaint.textSize = originalTextSize
                 }
            }
        }

        // Labels
        if (xLabels.isNotEmpty()) {
             // If too many labels, skip some
             val skip = if (xLabels.size > 7) xLabels.size / 7 else 1
             
             val labelStepX = graphWidth / max(1, xLabels.size - 1)
             xLabels.forEachIndexed { index, label ->
                 if (index % skip == 0) {
                     val x = padding + (index * labelStepX)
                     val y = height - 10f
                     canvas.drawText(label, x, y, textPaint)
                 }
             }
        }
        
        canvas.drawLine(padding, padding + graphHeight, width - padding, padding + graphHeight, axisPaint)
    }
}
