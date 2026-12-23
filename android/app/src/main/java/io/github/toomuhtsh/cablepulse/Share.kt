package io.github.toomuhtsh.cablepulse

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File

// Partage d'un résultat : une image dessinée sur le téléphone, transmise à
// l'application choisie par l'utilisateur. Rien ne part sans ce choix.

private const val WIDTH = 1080
private const val MARGIN = 72f

/** Ce que montre l'image partagée. */
data class ShareContent(
    val title: String,
    val subtitle: String,
    val headline: String,
    val facts: List<Pair<String, String>>,
    /** Puissance au fil de la charge, pour un suivi complet. */
    val curve: List<ChargePoint> = emptyList(),
)

fun shareResult(context: Context, content: ShareContent) {
    runCatching {
        val dir = File(context.cacheDir, "partage").apply { mkdirs() }
        val file = File(dir, "cablepulse.png")
        file.outputStream().use { renderShare(content).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.partage", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // L'aperçu du menu de partage a besoin du même droit de lecture.
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, "Partager le résultat").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Dessine l'image, toujours en clair : elle sera lue hors de l'application. */
fun renderShare(content: ShareContent): Bitmap {
    val width = (WIDTH - 2 * MARGIN).toInt()
    val title = layout(content.title, 56f, Light.onSurface.toArgb(), width, bold = true, lines = 3)
    val subtitle = layout(content.subtitle, 34f, Light.onSurfaceVariant.toArgb(), width, lines = 2)
    val headline = layout(content.headline, 48f, Light.primary.toArgb(), width, bold = true, lines = 3)
    val half = width / 2 - 16
    val rows = content.facts.map { (label, value) ->
        layout(label, 34f, Light.onSurfaceVariant.toArgb(), half, lines = 3) to
            layout(value, 34f, Light.onSurface.toArgb(), half, align = Layout.Alignment.ALIGN_OPPOSITE, lines = 3)
    }
    val curveHeight = if (hasCurve(content.curve)) 360f else 0f
    val rowsHeight = rows.sumOf { (a, b) -> maxOf(a.height, b.height) + 20 }
    val height = 180 + title.height + 12 + subtitle.height + 40 + headline.height + 40 +
        (if (curveHeight > 0) curveHeight.toInt() + 40 else 0) + rowsHeight + 120

    val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Light.surface.toArgb())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = 0xFF005EB8.toInt()
    canvas.drawRect(0f, 0f, WIDTH.toFloat(), 120f, paint)
    canvas.at(MARGIN, 32f, layout("CablePulse Probe", 44f, 0xFFFFFFFF.toInt(), width, bold = true))

    var y = 180f
    canvas.at(MARGIN, y, title)
    y += title.height + 12
    canvas.at(MARGIN, y, subtitle)
    y += subtitle.height + 40
    canvas.at(MARGIN, y, headline)
    y += headline.height + 40
    if (curveHeight > 0) {
        canvas.curve(content.curve, RectF(MARGIN, y, WIDTH - MARGIN, y + curveHeight))
        y += curveHeight + 40
    }
    rows.forEach { (label, value) ->
        canvas.at(MARGIN, y, label)
        canvas.at(MARGIN + width - half, y, value)
        y += maxOf(label.height, value.height) + 20
    }
    canvas.at(
        MARGIN,
        y + 30,
        layout("Mesuré sur ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}", 28f, Light.onSurfaceVariant.toArgb(), width),
    )
    return bitmap
}

private fun hasCurve(points: List<ChargePoint>) = points.count { it.powerMw != null } >= 2 && points.last().elapsedMs > 0

private fun Canvas.curve(raw: List<ChargePoint>, box: RectF) {
    val points = curvePoints(raw)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Light.surfaceContainer.toArgb()
    drawRoundRect(box, 24f, 24f, paint)
    val area = RectF(box.left + 24, box.top + 24, box.right - 24, box.bottom - 24)
    val duration = points.last().elapsedMs.toFloat()
    val peak = points.maxOf { it.powerMw ?: 0 }.coerceAtLeast(1).toFloat()
    val path = Path()
    points.filter { it.powerMw != null }.forEachIndexed { i, p ->
        val x = area.left + area.width() * p.elapsedMs / duration
        val y = area.bottom - area.height() * p.powerMw!!.coerceAtLeast(0) / peak
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    paint.color = Light.primary.toArgb()
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 6f
    paint.strokeJoin = Paint.Join.ROUND
    drawPath(path, paint)
}

private fun Canvas.at(x: Float, y: Float, layout: StaticLayout) {
    save()
    translate(x, y)
    layout.draw(this)
    restore()
}

private fun layout(
    text: String,
    size: Float,
    color: Int,
    width: Int,
    bold: Boolean = false,
    align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    lines: Int = 1,
): StaticLayout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    paint.textSize = size
    paint.color = color
    paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setMaxLines(lines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
}
