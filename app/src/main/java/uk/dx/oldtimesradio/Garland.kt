package uk.dx.oldtimesradio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Christmas on the set (1 December to 31 January, see [Season]): an old string of big
 * painted glass bulbs, the kind strung on sets in the forties and fifties, hung in swags
 * along the top edge of the case on a twisted dark green wire, with a red velvet bow and
 * a sprig of holly where the swags meet. The bulbs glow warm and twinkle slowly and
 * unevenly like old bulbs (never flashing), whether the set is playing or not: they're
 * plugged in separately. Laid over the case's top edge, so it hangs [overhang] above it.
 */
class GarlandView(ctx: Context) : CabinetView(ctx), MoodGlow {
    /** How far the hooks sit below this view's top: where the case's top edge is. */
    val overhang get() = 17 * d

    private class Bulb(val x: Float, val y: Float, val tilt: Float, val colour: Int, val speed: Float, val phase: Float, val lazy: Boolean)

    private val bulbs = ArrayList<Bulb>()
    private val wire = Path()
    private val hooks = ArrayList<Float>()
    private val wirePaint = paint(Color.rgb(0x1E, 0x2A, 0x18)) { style = Paint.Style.STROKE; strokeWidth = 1.6f * d; strokeCap = Paint.Cap.ROUND }
    private val twist = paint(Color.rgb(0x3A, 0x4A, 0x2C)) { style = Paint.Style.STROKE; strokeWidth = 0.7f * d; pathEffect = android.graphics.DashPathEffect(floatArrayOf(2.2f * d, 2.2f * d), 0f) }
    private val socket = paint()
    private val glass = paint()
    private val halo = paint()
    private val shine = paint(Color.argb(0x90, 255, 255, 255))
    private val clip = paint(Color.rgb(0x8A, 0x86, 0x7C))
    private val ribbon = paint()
    private val leaf = paint()
    private val vein = paint(Color.argb(0x80, 0x9A, 0xC0, 0x7A)) { style = Paint.Style.STROKE; strokeWidth = 0.6f * d }
    private val berry = paint()
    private val bulbPath = Path()
    private val p = Path()
    private val r = RectF()
    private var running = false

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (56 * d).toInt())

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val y0 = overhang
        hooks.clear(); hooks.addAll(listOf(0.05f, 0.28f, 0.5f, 0.72f, 0.95f).map { it * w })
        wire.reset()
        bulbs.clear()
        val rnd = Random(25)
        val colours = COLOURS
        var k = 0
        for (i in 0 until hooks.size - 1) {
            val a = hooks[i]; val b = hooks[i + 1]; val sag = 11 * d
            val seg = Path().apply { moveTo(a, y0); quadTo((a + b) / 2, y0 + 2 * sag, b, y0) }
            wire.addPath(seg)
            // Bulbs along each swag, clear of the hooks.
            val pm = PathMeasure(seg, false)
            val len = pm.length
            val n = ((len - 10 * d) / (26 * d)).toInt().coerceAtLeast(1)
            val pos = FloatArray(2)
            for (j in 0 until n) {
                pm.getPosTan(5 * d + (len - 10 * d) * (j + 0.5f) / n, pos, null)
                bulbs += Bulb(pos[0], pos[1], (rnd.nextFloat() - 0.5f) * 0.5f, colours[k++ % colours.size],
                    0.6f + rnd.nextFloat() * 0.9f, rnd.nextFloat() * 6.28f, rnd.nextInt(9) == 0)
            }
        }
        // One painted glass bulb, pointing down from its socket, drawn at the origin.
        val L = 12 * d; val Wd = 7.6f * d
        bulbPath.reset()
        bulbPath.moveTo(-Wd * 0.32f, 0f)
        bulbPath.cubicTo(-Wd * 0.62f, L * 0.35f, -Wd * 0.55f, L * 0.78f, 0f, L)
        bulbPath.cubicTo(Wd * 0.55f, L * 0.78f, Wd * 0.62f, L * 0.35f, Wd * 0.32f, 0f)
        bulbPath.close()
    }

    /** How bright a bulb is now: a slow, uneven glow; the odd lazy bulb dips now and then. */
    private fun brightness(b: Bulb, time: Float): Float {
        var v = 0.8f + 0.2f * sin(time * b.speed + b.phase)
        if (b.lazy) v *= 0.75f + 0.25f * (0.5f + 0.5f * sin(time * 0.37f + b.phase * 2))
        return v.coerceIn(0f, 1f)
    }

    override fun onDraw(c: Canvas) {
        val time = SystemClock.uptimeMillis() / 1000f
        // Halos first, so the wire and glass sit on the light they throw.
        for (b in bulbs) {
            val v = brightness(b, time)
            val cx = b.x + sin(b.tilt) * 8 * d; val cy = b.y + 3 * d + cos(b.tilt) * 8 * d
            halo.shader = RadialGradient(cx, cy, 13 * d, intArrayOf(alpha(b.colour, (0x80 * v).toInt()), alpha(b.colour, (0x28 * v).toInt()), alpha(b.colour, 0)),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, 13 * d, halo)
        }
        c.drawPath(wire, wirePaint); c.drawPath(wire, twist)
        for (b in bulbs) drawBulb(c, b, brightness(b, time))
        // Little wire hooks holding the string to the case, and the bow in the middle.
        for ((i, x) in hooks.withIndex()) if (i != 2) { c.drawCircle(x, overhang, 1.6f * d, clip) }
        drawBow(c, hooks[2], overhang)
        if (running) postInvalidateDelayed(70)
    }

    private fun drawBulb(c: Canvas, b: Bulb, v: Float) {
        c.save()
        c.translate(b.x, b.y)
        c.rotate(Math.toDegrees(b.tilt.toDouble()).toFloat())
        // Socket: a little dark green bakelite cylinder clipped to the wire.
        socket.shader = LinearGradient(-2 * d, 0f, 2 * d, 0f, intArrayOf(Color.rgb(0x10, 0x18, 0x0C), Color.rgb(0x3C, 0x4C, 0x30), Color.rgb(0x0C, 0x12, 0x08)), null, Shader.TileMode.CLAMP)
        r.set(-2 * d, -0.5f * d, 2 * d, 3.5f * d); c.drawRoundRect(r, 0.8f * d, 0.8f * d, socket)
        // Painted glass, lit from inside: hot near the filament, the paint's colour round it.
        c.translate(0f, 3.2f * d)
        val hot = Radio.mix(b.colour, Color.WHITE, 0.55f * v)
        val dark = Radio.mix(b.colour, Color.BLACK, 0.55f)
        glass.shader = RadialGradient(0f, 4.5f * d, 6 * d, intArrayOf(Radio.mix(dark, hot, v), Radio.mix(dark, b.colour, 0.4f + 0.6f * v), dark),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(bulbPath, glass)
        // Where the paint has worn thin, and a glint on the glass.
        c.drawCircle(-1.5f * d, 3.5f * d, 0.9f * d, shine.apply { alpha = (0x70 * v).toInt() + 0x20 })
        c.restore()
    }

    /** A red velvet bow with two holly leaves and three berries behind it. */
    private fun drawBow(c: Canvas, x: Float, y: Float) {
        c.save(); c.scale(1.4f, 1.4f, x, y)
        // Holly leaves, spiky, angled out either side.
        for (s in listOf(-1f, 1f)) {
            c.save(); c.translate(x, y + 2 * d); c.rotate(s * 70f)
            p.reset()
            p.moveTo(0f, 0f)
            val len = 18 * d; val wd = 4.6f * d
            for (i in 1..4) { val t = i / 4f; p.lineTo(-wd * (if (i % 2 == 0) 0.7f else 1f) * sin(t * 3.14f).coerceAtLeast(0.2f), -len * t + 1.5f * d) }
            p.lineTo(0f, -len)
            for (i in 3 downTo 1) { val t = i / 4f; p.lineTo(wd * (if (i % 2 == 0) 0.7f else 1f) * sin(t * 3.14f).coerceAtLeast(0.2f), -len * t + 1.5f * d) }
            p.close()
            leaf.shader = LinearGradient(-wd, 0f, wd, -len, Color.rgb(0x1E, 0x4A, 0x22), Color.rgb(0x0E, 0x2A, 0x12), Shader.TileMode.CLAMP)
            c.drawPath(p, leaf)
            c.drawLine(0f, 0f, 0f, -len + 1.5f * d, vein)
            c.restore()
        }
        // Berries.
        for ((dx, dy) in listOf(-3.2f to -2.5f, 0.5f to -4.5f, 3.6f to -2f)) {
            val bx = x + dx * d; val by = y + dy * d
            berry.shader = RadialGradient(bx - 0.7f * d, by - 0.7f * d, 2.6f * d, intArrayOf(Color.rgb(0xFF, 0x9A, 0x8A), Color.rgb(0xC8, 0x18, 0x14), Color.rgb(0x6A, 0x08, 0x08)),
                floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(bx, by, 2.1f * d, berry)
        }
        // The bow: two loops and two tails of red velvet, a knot in the middle.
        ribbon.shader = LinearGradient(x, y - 6 * d, x, y + 10 * d, Color.rgb(0xC4, 0x24, 0x1C), Color.rgb(0x6A, 0x0C, 0x0A), Shader.TileMode.CLAMP)
        for (s in listOf(-1f, 1f)) {
            p.reset()   // loop
            p.moveTo(x, y + 1 * d)
            p.cubicTo(x + s * 4 * d, y - 7 * d, x + s * 12 * d, y - 5 * d, x + s * 10 * d, y + 1 * d)
            p.cubicTo(x + s * 9 * d, y + 5 * d, x + s * 4 * d, y + 4 * d, x, y + 2 * d)
            p.close(); c.drawPath(p, ribbon)
            p.reset()   // tail, cut in a swallowtail at the end
            p.moveTo(x - s * 0.5f * d, y + 2 * d)
            p.lineTo(x + s * 6 * d, y + 13 * d)
            p.lineTo(x + s * 4.5f * d, y + 11.5f * d)
            p.lineTo(x + s * 3 * d, y + 14 * d)
            p.lineTo(x + s * 1.5f * d, y + 2.5f * d)
            p.close(); c.drawPath(p, ribbon)
        }
        ribbon.shader = RadialGradient(x - 0.6f * d, y + 1 * d, 3.5f * d, Color.rgb(0xE0, 0x40, 0x34), Color.rgb(0x8A, 0x10, 0x0C), Shader.TileMode.CLAMP)
        c.drawCircle(x, y + 1.5f * d, 2.8f * d, ribbon)
        // The velvet's sheen.
        Wear.scuffs(c, RectF(x - 12 * d, y - 6 * d, x + 12 * d, y + 14 * d), 26, 2, d, alpha = 22)
        c.restore()
    }

    private fun alpha(c: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    override fun glows(): List<Glow> = bulbs.map { b ->
        val cx = b.x + sin(b.tilt) * 8 * d; val cy = b.y + 3 * d + cos(b.tilt) * 8 * d
        Glow(RectF(cx - 5 * d, cy - 5 * d, cx + 5 * d, cy + 5 * d), b.colour, 0.7f)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); running = true; invalidate() }
    override fun onDetachedFromWindow() { running = false; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(v: android.view.View, visibility: Int) {
        super.onVisibilityChanged(v, visibility)
        running = visibility == VISIBLE && isAttachedToWindow
        if (running) invalidate()
    }

    private companion object {
        /** Old painted bulbs: red, green, amber, blue and warm white, a little faded. */
        val COLOURS = intArrayOf(Color.rgb(0xE8, 0x34, 0x24), Color.rgb(0x3A, 0xB0, 0x48), Color.rgb(0xFF, 0x9C, 0x2C),
            Color.rgb(0x3C, 0x6C, 0xE0), Color.rgb(0xFF, 0xE4, 0xB4))
    }
}
