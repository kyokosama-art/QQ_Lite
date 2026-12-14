package io.qqlite.runtime

import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider

fun floatBar(bar: View, root: View, glass: Boolean, miuix: Boolean) {
    val lp = bar.layoutParams as? ViewGroup.MarginLayoutParams ?: return
    val dp = bar.resources.displayMetrics.density
    val side = (24 * dp).toInt()
    lp.setMargins(side, lp.topMargin, side, (12 * dp).toInt())
    bar.layoutParams = lp
    (bar.parent as? ViewGroup)?.apply { background = null; clipChildren = false; clipToPadding = false }

    val dark = bar.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    val radius = (if (miuix) 28 else 16) * dp
    // Material 3 风格在 Android 12+ 使用系统动态色着色
    val tint = if (!miuix && Build.VERSION.SDK_INT >= 31) bar.context.getColor(
        if (dark) android.R.color.system_accent2_800 else android.R.color.system_accent2_100
    ) else if (dark) Color.rgb(30, 30, 32) else Color.rgb(250, 250, 252)
    val content = root.findViewById<View>(android.R.id.tabcontent)
    bar.background = GlassDrawable(bar, content, tint, glass, radius)
    bar.outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, radius)
    }
    bar.clipToOutline = true
    bar.elevation = 8 * dp
    if (glass) bar.viewTreeObserver.addOnScrollChangedListener { bar.invalidate() }
}

private class GlassDrawable(
    private val host: View, private val content: View?,
    private val tint: Int, private val glass: Boolean, private val radius: Float,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val node = if (glass && Build.VERSION.SDK_INT >= 31) RenderNode("qqlite_glass") else null
    private var recording = false

    override fun draw(canvas: Canvas) {
        val w = bounds.width(); val h = bounds.height()
        if (w <= 0 || h <= 0) return
        val rect = RectF(bounds)
        var blurred = false
        // 仅当底栏不是内容区子孙时采样，避免递归绘制
        if (Build.VERSION.SDK_INT >= 31 && node != null && content != null && !recording &&
            canvas.isHardwareAccelerated && !isInside(host, content)
        ) {
            val a = IntArray(2); val b = IntArray(2)
            host.getLocationInWindow(a); content.getLocationInWindow(b)
            recording = true
            node.setPosition(0, 0, w, h)
            node.setRenderEffect(RenderEffect.createBlurEffect(40f, 40f, Shader.TileMode.CLAMP))
            val c = node.beginRecording()
            try {
                c.translate((b[0] - a[0]).toFloat(), (b[1] - a[1]).toFloat())
                content.draw(c)
            } finally {
                node.endRecording(); recording = false
            }
            canvas.drawRenderNode(node)
            blurred = true
        }
        // 模糊可用时用低透明度着色，否则退化为亚克力
        val alpha = if (!glass) 250 else if (blurred) 130 else 225
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(alpha, Color.red(tint), Color.green(tint), Color.blue(tint))
        canvas.drawRoundRect(rect, radius, radius, paint)
        if (!glass) return
        paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
            intArrayOf(0x55FFFFFF, 0x00FFFFFF, 0x22FFFFFF), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    private fun isInside(child: View, parent: View): Boolean {
        var p = child.parent
        while (p is View) { if (p === parent) return true; p = p.parent }
        return false
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
