package uk.dx.oldtimesradio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Christmas on the set (1 December to 31 January, see [Season]), dressed the way a
 * family would have dressed their wireless in the forties: a bushy fir garland in swags
 * along the top edge with pine cones, an old string of painted glass bulbs and a little
 * silver lametta tinsel through it, three mercury-glass baubles hanging on threads, and a
 * red velvet bow with holly. In the lid, a smaller bough with lights and a propped-up
 * greeting card. ([SideLightsView] runs lights down the sides of the whole stack.)
 *
 * The bulbs glow and twinkle slowly and unevenly and the tinsel shimmers, whether or not
 * the set is playing. The still parts are painted once
 * into a bitmap; only the moving parts are redrawn, about 14 times a second.
 *
 * Laid over the top edge of the case (or lid): hooks sit [overhang] below this view's top.
 */
class ChristmasView(ctx: Context, private val lid: Boolean) : CabinetView(ctx), MoodGlow {
    /** How far the garland's hooks sit below this view's top: where the case's top edge is. */
    val overhang get() = (if (lid) 8 else 20) * d

    private class Bulb(val x: Float, val y: Float, val tilt: Float, val colour: Int, val speed: Float, val phase: Float, val lazy: Boolean)
    private class Strand(val x: Float, val y: Float, val len: Float, val seed: Int)

    private val bulbs = ArrayList<Bulb>()
    private val strands = ArrayList<Strand>()
    private val bubblers = ArrayList<Triple<Float, Float, Int>>()   // x, base y, colour
    private var bowX = 0f; private var bowY = 0f; private var bowScale = 1.5f
    private var still: Bitmap? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private val bulbPath = Path()
    private val r = RectF()
    private var running = false

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), ((if (lid) 82 else 100) * d).toInt())

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        bulbs.clear(); strands.clear(); bubblers.clear()
        if (w <= 0 || h <= 0) return
        val L = 12 * d; val wd = 7.6f * d
        bulbPath.reset()
        bulbPath.moveTo(-wd * 0.32f, 0f)
        bulbPath.cubicTo(-wd * 0.62f, L * 0.35f, -wd * 0.55f, L * 0.78f, 0f, L)
        bulbPath.cubicTo(wd * 0.55f, L * 0.78f, wd * 0.62f, L * 0.35f, wd * 0.32f, 0f)
        bulbPath.close()

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val y0 = overhang
        val fw = w.toFloat()
        if (lid) {
            val hooks = listOf(10 * d, fw * 0.5f, fw - 10 * d)
            val swags = listOf(swag(hooks[0], hooks[1], y0, 7 * d), swag(hooks[1], hooks[2], y0, 7 * d))
            val rnd = Random(77); var k = 2
            for (sw in swags) for (j in 1 until 5) addBulb(sw[(j * 60 / 5f).roundToInt()], rnd, k++)
            swags.forEachIndexed { i, sw -> fir(c, sw, 90 + i, 9 * d) }
            cone(c, hooks[0] + 2 * d, y0 + 4 * d, 9 * d, -0.3f); cone(c, hooks[2] - 2 * d, y0 + 4 * d, 9 * d, 0.3f)
            card(c, fw - 46 * d, y0 + 36 * d, 58 * d, 40 * d, 0.13f)
            cardAt.set(fw - 46 * d - 29 * d, y0 + 36 * d - 20 * d, fw - 46 * d + 29 * d, y0 + 36 * d + 20 * d)
            bowX = hooks[1]; bowY = y0 + 1 * d; bowScale = 1.0f
        } else {
            val hooks = listOf(0.05f, 0.28f, 0.5f, 0.72f, 0.95f).map { 4 * d + it * (fw - 8 * d) }
            val swags = (0 until 4).map { swag(hooks[it], hooks[it + 1], y0, 11 * d) }
            // The case's layout, so baubles hang over the grille clear of the magic eye.
            val fx = 12 * d; val fwi = fw - 24 * d; val gw = (fwi - 10 * d) * 1.6f / 2.6f
            val ex = fx + gw / 2; val tx = fx + gw + 10 * d; val tw = fwi - gw - 10 * d
            val rnd = Random(25); var k = 0
            for (sw in swags) for (j in 1 until 5) addBulb(sw[(j * 60 / 5f).roundToInt()], rnd, k++)
            val baubles = listOf(Bauble(fx + gw * 0.14f, 52f, 8.5f, 0, 0), Bauble(ex + gw * 0.24f, 64f, 8f, 1, 1),
                Bauble(tx + tw * 0.1f, 40f, 6.5f, 2, 1))
            stroke.color = Color.argb(0x8C, 0xC8, 0xBE, 0xA0); stroke.strokeWidth = 0.5f * d
            for (b in baubles) c.drawLine(b.x, y0 + 8 * d, b.x, y0 + (b.len - b.r - 3) * d, stroke)
            swags.forEachIndexed { i, sw -> fir(c, sw, 31 + i, 10 * d) }
            hooks.forEachIndexed { i, hx -> if (i != 2) { cone(c, hx - 3 * d, y0 + 5 * d, 9 * d, -0.5f); cone(c, hx + 4 * d, y0 + 6 * d, 8 * d, 0.6f) } }
            for (b in baubles) bauble(c, b.x, y0 + b.len * d, b.r * d, BAUBLES[b.colour], b.colour * 7 + 3, b.kind)
            swags.forEachIndexed { i, sw -> for (j in 0 until 60 step 12) strands += Strand(sw[j].first, sw[j].second + 4 * d, (10 + (j * 13) % 6) * d, j + i * 61) }
            bowX = hooks[2]; bowY = y0 + 2 * d; bowScale = 1.15f
        }
        still?.recycle(); still = bmp
    }

    /** Where the greeting card is (unturned; it's propped at [CARD_TILT] degrees). */
    private val cardAt = RectF()

    /**
     * Under the mood light the card is paper in a dark room: dimmed evenly all over, with
     * a little warm light round its painted candle, rather than half lit by the nameplate.
     */
    private fun cardInTheDark(c: Canvas) {
        if (!Mood.on || cardAt.isEmpty) return
        c.save(); c.rotate(CARD_TILT, cardAt.centerX(), cardAt.centerY())
        fill.shader = null; fill.color = Color.argb(0x7C, 0x1A, 0x0E, 0x06)
        c.drawRect(cardAt, fill)
        val fx = cardAt.left + cardAt.width() * 0.18f + 2.5f * d; val fy = cardAt.centerY() - cardAt.height() * 0.16f
        fill.shader = RadialGradient(fx, fy, cardAt.height() * 0.6f, Color.argb(0x70, 0xFF, 0xB0, 0x50), Color.argb(0, 0xFF, 0xB0, 0x50), Shader.TileMode.CLAMP)
        c.drawRect(cardAt, fill); fill.shader = null
        c.restore()
    }

    private class Bauble(val x: Float, val len: Float, val r: Float, val colour: Int, val kind: Int)

    private fun addBulb(p: Pair<Float, Float>, rnd: Random, k: Int) {
        bulbs += Bulb(p.first, p.second, (rnd.nextFloat() - 0.5f) * 0.5f, BULBS[k % BULBS.size],
            0.6f + rnd.nextFloat() * 0.9f, rnd.nextFloat() * 6.28f, rnd.nextInt(9) == 0)
    }

    /** Points along a swag hung between two hooks. */
    private fun swag(a: Float, b: Float, y0: Float, sag: Float) = (0..60).map { j ->
        val t = j / 60f
        Pair((1 - t) * (1 - t) * a + 2 * (1 - t) * t * (a + b) / 2 + t * t * b,
            (1 - t) * (1 - t) * y0 + 2 * (1 - t) * t * (y0 + 2 * sag) + t * t * y0)
    }

    // ---- Moving parts ----

    private fun brightness(b: Bulb, time: Float): Float {
        var v = 0.8f + 0.2f * sin(time * b.speed + b.phase)
        if (b.lazy) v *= 0.75f + 0.25f * (0.5f + 0.5f * sin(time * 0.37f + b.phase * 2))
        return v.coerceIn(0f, 1f)
    }

    override fun onDraw(c: Canvas) {
        val time = SystemClock.uptimeMillis() / 1000f
        for (b in bulbs) halo(c, b.x + sin(b.tilt) * 8 * d, b.y + 11 * d, b.colour, brightness(b, time), 13 * d)
        still?.let { c.drawBitmap(it, 0f, 0f, null) }
        cardInTheDark(c)
        for (s in strands) tinsel(c, s, time)
        for (b in bulbs) bulb(c, b, brightness(b, time))
        for ((x, y, col) in bubblers) bubbleLight(c, x, y, col, time)
        bow(c, bowX, bowY, bowScale)
        if (running) postInvalidateDelayed(70)
    }

    private fun halo(c: Canvas, x: Float, y: Float, col: Int, v: Float, rad: Float) {
        fill.shader = RadialGradient(x, y, rad, intArrayOf(a(col, (0x8C * v).toInt()), a(col, (0x2E * v).toInt()), a(col, 0)),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, rad, fill)
        fill.shader = null
    }

    private fun bulb(c: Canvas, b: Bulb, v: Float) {
        c.save(); c.translate(b.x, b.y); c.rotate(Math.toDegrees(b.tilt.toDouble()).toFloat())
        fill.shader = LinearGradient(-2 * d, 0f, 2 * d, 0f, intArrayOf(Color.rgb(0x10, 0x18, 0x0C), Color.rgb(0x3C, 0x4C, 0x30), Color.rgb(0x0C, 0x12, 0x08)), null, Shader.TileMode.CLAMP)
        r.set(-2 * d, -0.5f * d, 2 * d, 3.5f * d); c.drawRoundRect(r, 0.8f * d, 0.8f * d, fill)
        c.translate(0f, 3.2f * d)
        val hot = Radio.mix(b.colour, Color.WHITE, 0.55f * v); val dark = Radio.mix(b.colour, Color.BLACK, 0.55f)
        fill.shader = RadialGradient(0f, 4.5f * d, 6 * d, intArrayOf(Radio.mix(dark, hot, v), Radio.mix(dark, b.colour, 0.4f + 0.6f * v), dark),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(bulbPath, fill)
        fill.shader = null; fill.color = Color.argb(0x72, 255, 255, 255)
        c.drawCircle(-1.5f * d, 3.5f * d, 0.9f * d, fill)
        c.restore()
    }

    /** Fine silver foil strands, catching the light as they turn. */
    private fun tinsel(c: Canvas, s: Strand, time: Float) {
        val rnd = Random(s.seed)
        stroke.strokeWidth = 0.5f * d
        repeat(5) {
            val x = s.x + (rnd.nextFloat() - 0.5f) * 5 * d
            val l = s.len * (0.6f + rnd.nextFloat() * 0.5f)
            val sh = 0.45f + 0.55f * (0.5f + 0.5f * sin(time * (1 + rnd.nextFloat() * 2) + rnd.nextFloat() * 6))
            val grey = 215 + (rnd.nextFloat() * 40).toInt()
            stroke.color = Color.argb((255 * (0.35f + 0.45f * sh)).toInt(), grey, grey, 225)
            path.reset(); path.moveTo(x, s.y)
            path.cubicTo(x + (rnd.nextFloat() - 0.5f) * 3 * d, s.y + l * 0.3f, x + (rnd.nextFloat() - 0.5f) * 4 * d, s.y + l * 0.7f,
                x + (rnd.nextFloat() - 0.5f) * 3 * d, s.y + l)
            c.drawPath(path, stroke)
            val glintAt = rnd.nextFloat()
            if (sh > 0.85f) { fill.color = Color.argb(0xE6, 255, 255, 255); c.drawRect(x - 0.5f * d, s.y + l * glintAt, x + 0.5f * d, s.y + l * glintAt + d, fill) }
        }
    }

    /** A bubble light: a glass candle of coloured liquid over a lit base, bubbles rising. */
    private fun bubbleLight(c: Canvas, x: Float, y: Float, col: Int, time: Float) {
        c.save(); c.translate(x, y); c.scale(1.5f, 1.5f)
        halo(c, 0f, -14 * d, col, 1f, 18 * d)
        fill.shader = LinearGradient(-4 * d, 0f, 4 * d, 0f, intArrayOf(Radio.mix(col, Color.BLACK, 0.5f), Radio.mix(col, Color.WHITE, 0.35f), Radio.mix(col, Color.BLACK, 0.5f)), null, Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(-4.2f * d, 0f); path.lineTo(-3.4f * d, -9 * d); path.lineTo(3.4f * d, -9 * d); path.lineTo(4.2f * d, 0f); path.close()
        c.drawPath(path, fill)
        val th = 24 * d
        fill.shader = LinearGradient(-2 * d, 0f, 2 * d, 0f, intArrayOf(a(Radio.mix(col, Color.BLACK, 0.3f), 0xD8), a(Radio.mix(col, Color.WHITE, 0.5f), 0xF2), a(Radio.mix(col, Color.BLACK, 0.4f), 0xD8)), null, Shader.TileMode.CLAMP)
        r.set(-2 * d, -9 * d - th, 2 * d, -9 * d); c.drawRoundRect(r, 2 * d, 2 * d, fill)
        fill.shader = null
        val rnd = Random(col)
        fill.color = Color.argb(0xC0, 255, 255, 255)
        repeat(7) {
            val sp = 0.25f + rnd.nextFloat() * 0.25f; val off = rnd.nextFloat()
            val f = (time * sp + off) % 1f
            c.drawCircle((rnd.nextFloat() - 0.5f) * 1.6f * d, -10 * d - f * (th - 3 * d), (0.5f + rnd.nextFloat() * 0.5f) * d, fill)
        }
        fill.color = Color.argb(0x80, 255, 255, 255)
        c.drawRect(-1.3f * d, -9 * d - th + 2 * d, -0.7f * d, -11 * d, fill)
        c.restore()
    }

    /** A red velvet bow with holly leaves and berries behind it. */
    private fun bow(c: Canvas, x: Float, y: Float, sc: Float) {
        c.save(); c.scale(sc, sc, x, y)
        for (s in listOf(-1f, 1f)) for (extra in listOf(0f, 22f)) {
            c.save(); c.translate(x, y + 2 * d); c.rotate(s * (70f + extra))
            leaf(c, 18 * d, 4.6f * d, vertical = true)
            c.restore()
        }
        for ((dx, dy) in listOf(-3.2f to -2.5f, 0.5f to -4.5f, 3.6f to -2f, -1f to -6.5f)) berry(c, x + dx * d, y + dy * d)
        fill.shader = LinearGradient(x, y - 6 * d, x, y + 10 * d, Color.rgb(0xC4, 0x24, 0x1C), Color.rgb(0x6A, 0x0C, 0x0A), Shader.TileMode.CLAMP)
        for (s in listOf(-1f, 1f)) {
            path.reset(); path.moveTo(x, y + d)
            path.cubicTo(x + s * 4 * d, y - 7 * d, x + s * 12 * d, y - 5 * d, x + s * 10 * d, y + d)
            path.cubicTo(x + s * 9 * d, y + 5 * d, x + s * 4 * d, y + 4 * d, x, y + 2 * d)
            path.close(); c.drawPath(path, fill)
            path.reset(); path.moveTo(x - s * 0.5f * d, y + 2 * d); path.lineTo(x + s * 6 * d, y + 13 * d)
            path.lineTo(x + s * 4.5f * d, y + 11.5f * d); path.lineTo(x + s * 3 * d, y + 14 * d); path.lineTo(x + s * 1.5f * d, y + 2.5f * d)
            path.close(); c.drawPath(path, fill)
        }
        fill.shader = RadialGradient(x - 0.6f * d, y + d, 3.5f * d, Color.rgb(0xE0, 0x40, 0x34), Color.rgb(0x8A, 0x10, 0x0C), Shader.TileMode.CLAMP)
        c.drawCircle(x, y + 1.5f * d, 2.8f * d, fill)
        fill.shader = null
        c.restore()
    }

    // ---- Still parts (painted once) ----

    /** A bushy fir bough along the path: drooping twigs, each with needles off it. */
    private fun fir(c: Canvas, pts: List<Pair<Float, Float>>, seed: Int, thick: Float) {
        val rnd = Random(seed)
        val cols = intArrayOf(Color.rgb(0x0C, 0x20, 0x10), Color.rgb(0x18, 0x3C, 0x1E), Color.rgb(0x2A, 0x58, 0x2C), Color.rgb(0x46, 0x7A, 0x40))
        for (pass in 0 until 4) for ((x, y) in pts.filterIndexed { i, _ -> i % 2 == 0 }) repeat(if (pass < 2) 3 else 2) {
            val l = (5 * d + rnd.nextFloat() * thick) * (1 - pass * 0.12f)
            val ang = (Math.PI / 2 + (rnd.nextFloat() - 0.5f) * 2.6f).toFloat()
            val ex = x + cos(ang) * l; val ey = y + sin(ang) * l * 0.75f
            stroke.color = Radio.mix(cols[pass], Color.BLACK, rnd.nextFloat() * 0.25f)
            stroke.strokeWidth = 0.9f * d; c.drawLine(x, y, ex, ey, stroke)
            stroke.strokeWidth = 0.6f * d
            for (n in 1 until 5) {
                val t = n / 5f; val nx = x + (ex - x) * t; val ny = y + (ey - y) * t
                val na = ang + if (n % 2 == 1) 0.9f else -0.9f; val nl = (2.2f + rnd.nextFloat() * 1.6f) * d
                c.drawLine(nx, ny, nx + cos(na) * nl, ny + sin(na) * nl, stroke)
            }
        }
    }

    private fun cone(c: Canvas, x: Float, y: Float, sz: Float, rot: Float) {
        c.save(); c.translate(x, y); c.rotate(Math.toDegrees(rot.toDouble()).toFloat())
        for (row in 0 until 6) for (k in 0 until 5) {
            val yy = row * sz * 0.28f - sz * 0.7f; val xx = (k - 2) * sz * 0.22f * (1 - abs(row - 2.5f) / 4)
            fill.shader = RadialGradient(xx, yy, sz * 0.22f, Color.rgb(0x8A, 0x5A, 0x30), Color.rgb(0x3A, 0x20, 0x10), Shader.TileMode.CLAMP)
            r.set(xx - sz * 0.14f, yy - sz * 0.12f, xx + sz * 0.14f, yy + sz * 0.12f); c.drawOval(r, fill)
        }
        fill.shader = null
        c.restore()
    }

    /** Cotton-wool snow laid along the ledge in soft tufts. */
    private fun cotton(c: Canvas, x: Float, y: Float, w: Float, seed: Int) {
        val rnd = Random(seed)
        repeat((w / (1.8f * d)).toInt()) {
            val px = x + rnd.nextFloat() * w; val py = y + (rnd.nextFloat() - 0.7f) * 4 * d; val rad = (2.5f + rnd.nextFloat() * 3.5f) * d
            fill.shader = RadialGradient(px, py, rad, intArrayOf(Color.argb(0x99, 255, 252, 244), Color.argb(0x48, 240, 236, 226), Color.argb(0, 225, 222, 214)),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(px, py, rad, fill)
        }
        fill.shader = null
    }

    /** A mercury-glass bauble: silvered glass under faded colour, a painted band or an indent, worn in spots. */
    private fun bauble(c: Canvas, x: Float, y: Float, rad: Float, col: Int, seed: Int, kind: Int) {
        val rnd = Random(seed)
        stroke.color = Color.argb(0xCC, 0xC8, 0xBE, 0x96); stroke.strokeWidth = 0.7f * d
        c.drawCircle(x, y - rad - 3.2f * d, 1.6f * d, stroke)
        fill.shader = LinearGradient(x - 2.4f * d, 0f, x + 2.4f * d, 0f, intArrayOf(Color.rgb(0x6A, 0x5A, 0x30), Color.rgb(0xE8, 0xD8, 0xA0), Color.rgb(0x5A, 0x4A, 0x20)), null, Shader.TileMode.CLAMP)
        r.set(x - 2.4f * d, y - rad - 2.2f * d, x + 2.4f * d, y - rad + 0.8f * d); c.drawRoundRect(r, 0.6f * d, 0.6f * d, fill)
        fill.shader = RadialGradient(x - rad * 0.35f, y - rad * 0.4f, rad * 1.05f,
            intArrayOf(Color.WHITE, Radio.mix(col, Color.WHITE, 0.45f), col, Radio.mix(col, Color.BLACK, 0.6f)), floatArrayOf(0f, 0.18f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, rad, fill)
        fill.shader = null
        if (kind == 0) {   // painted band with mica glitter
            c.save(); path.reset(); path.addCircle(x, y, rad, Path.Direction.CW); c.clipPath(path)
            fill.color = Color.argb(0x8C, 250, 245, 235); c.drawRect(x - rad, y - rad * 0.22f, x + rad, y + rad * 0.22f, fill)
            fill.color = a(Radio.mix(col, Color.BLACK, 0.3f), 0xCC)
            for (i in 0 until 6) c.drawCircle(x - rad + i * rad * 0.4f + rad * 0.2f, y, rad * 0.09f, fill)
            repeat(18) { fill.color = Color.argb((255 * (0.3f + rnd.nextFloat() * 0.6f)).toInt(), 255, 255, 255)
                val gx = x - rad + rnd.nextFloat() * 2 * rad; val gy = y - rad * 0.2f + rnd.nextFloat() * rad * 0.4f
                c.drawRect(gx, gy, gx + 0.6f * d, gy + 0.6f * d, fill) }
            c.restore()
        } else {   // an indent: a dimple full of reflected light
            val ix = x + rad * 0.1f; val iy = y + rad * 0.05f
            fill.shader = RadialGradient(ix, iy, rad * 0.55f, intArrayOf(Color.argb(0xD8, 255, 255, 255), a(Radio.mix(col, Color.WHITE, 0.3f), 0xE6),
                a(Radio.mix(col, Color.BLACK, 0.5f), 0xCC), a(col, 0)), floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(ix, iy, rad * 0.55f, fill)
            fill.shader = null
        }
        // Silvering worn away in spots, and a window's reflection.
        repeat(5) {
            val an = rnd.nextFloat() * 6.28f; val rr = rnd.nextFloat() * rad * 0.8f
            fill.color = Color.argb((255 * (0.15f + rnd.nextFloat() * 0.2f)).toInt(), 30, 25, 20)
            c.drawCircle(x + cos(an) * rr, y + sin(an) * rr, (0.6f + rnd.nextFloat() * 1.4f) * d, fill)
        }
        fill.color = Color.argb(0xCC, 255, 255, 255)
        c.save(); c.rotate(-34f, x - rad * 0.38f, y - rad * 0.42f)
        r.set(x - rad * 0.54f, y - rad * 0.52f, x - rad * 0.22f, y - rad * 0.32f); c.drawOval(r, fill)
        c.restore()
    }

    /** A 1940s greeting card propped in the lid: a painted candle and holly, "Season's Greetings". */
    private fun card(c: Canvas, x: Float, y: Float, w: Float, h: Float, rot: Float) {
        c.save(); c.translate(x, y); c.rotate(Math.toDegrees(rot.toDouble()).toFloat())
        fill.color = Color.argb(0x70, 0, 0, 0); r.set(-w / 2 + d, -h / 2 + 2.5f * d, w / 2 + d, h / 2 + 2.5f * d); c.drawRect(r, fill)
        fill.color = Color.rgb(0xEF, 0xE4, 0xC8); r.set(-w / 2, -h / 2, w / 2, h / 2); c.drawRect(r, fill)
        stroke.color = Color.rgb(0xA8, 0x26, 0x1E); stroke.strokeWidth = 1.2f * d
        r.set(-w / 2 + 2.5f * d, -h / 2 + 2.5f * d, w / 2 - 2.5f * d, h / 2 - 2.5f * d); c.drawRect(r, stroke)
        val cx = -w * 0.32f
        fill.color = Color.rgb(0xE8, 0xDC, 0xC0); c.drawRect(cx, -h * 0.1f, cx + 5 * d, h * 0.24f, fill)
        fill.color = Color.rgb(0xFF, 0xC8, 0x60); r.set(cx + 0.9f * d, -h * 0.16f - 3 * d, cx + 4.1f * d, -h * 0.16f + 3 * d); c.drawOval(r, fill)
        fill.color = Color.rgb(0x2E, 0x5A, 0x2A)
        c.save(); c.rotate(-23f, cx - 2 * d, h * 0.22f); r.set(cx - 7 * d, h * 0.22f - 2 * d, cx + 3 * d, h * 0.22f + 2 * d); c.drawOval(r, fill); c.restore()
        c.save(); c.rotate(23f, cx + 7 * d, h * 0.22f); r.set(cx + 2 * d, h * 0.22f - 2 * d, cx + 12 * d, h * 0.22f + 2 * d); c.drawOval(r, fill); c.restore()
        fill.color = Color.rgb(0xC8, 0x18, 0x14); c.drawCircle(cx + 2.5f * d, h * 0.2f, 1.5f * d, fill)
        fill.color = Color.rgb(0x7A, 0x1A, 0x14); fill.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        fill.textSize = 8.5f * d; fill.textAlign = Paint.Align.CENTER
        c.drawText("Season's", w * 0.12f, -h * 0.04f, fill); c.drawText("Greetings", w * 0.12f, h * 0.2f, fill)
        fill.color = Color.argb(0x26, 120, 90, 40); c.drawCircle(w * 0.3f, h * 0.25f, 6 * d, fill)   // a little foxing
        c.restore()
    }

    // ---- Shared bits ----

    /** A spiky holly leaf, drawn along +y (vertical) from the origin. */
    private fun leaf(c: Canvas, len: Float, wd: Float, vertical: Boolean) {
        path.reset(); path.moveTo(0f, 0f)
        for (i in 1..4) { val t = i / 4f; path.lineTo(-wd * (if (i % 2 == 0) 0.7f else 1f) * max(0.2f, sin(t * 3.14f)), -len * t + 1.5f * d) }
        path.lineTo(0f, -len)
        for (i in 3 downTo 1) { val t = i / 4f; path.lineTo(wd * (if (i % 2 == 0) 0.7f else 1f) * max(0.2f, sin(t * 3.14f)), -len * t + 1.5f * d) }
        path.close()
        fill.shader = LinearGradient(-wd, 0f, wd, -len, Color.rgb(0x2A, 0x5E, 0x2C), Color.rgb(0x0E, 0x2A, 0x12), Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        stroke.color = Color.argb(0x80, 0x9A, 0xC0, 0x7A); stroke.strokeWidth = 0.6f * d
        c.drawLine(0f, 0f, 0f, -len + 1.5f * d, stroke)
    }

    private fun berry(c: Canvas, x: Float, y: Float) {
        fill.shader = RadialGradient(x - 0.7f * d, y - 0.7f * d, 2.6f * d, intArrayOf(Color.rgb(0xFF, 0x9A, 0x8A), Color.rgb(0xC8, 0x18, 0x14), Color.rgb(0x6A, 0x08, 0x08)),
            floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, 2.1f * d, fill); fill.shader = null
    }

    private fun a(c: Int, alpha: Int) = Color.argb(alpha.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    override fun glows(): List<Glow> = (if (lid && !cardAt.isEmpty)
        listOf(Glow(RectF(cardAt), Mood.AMBER, 0.15f, screen = true, angle = CARD_TILT, onTop = true)) else emptyList()) +
        bulbs.map { b -> val cx = b.x + sin(b.tilt) * 8 * d; val cy = b.y + 11 * d; Glow(RectF(cx - 5 * d, cy - 5 * d, cx + 5 * d, cy + 5 * d), b.colour, 0.7f) } +
        bubblers.map { (x, y, col) -> Glow(RectF(x - 6 * d, y - 60 * d, x + 6 * d, y - 6 * d), col, 0.8f) }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); running = visibility == VISIBLE; invalidate() }
    override fun onDetachedFromWindow() { running = false; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(v: android.view.View, visibility: Int) {
        super.onVisibilityChanged(v, visibility)
        running = visibility == VISIBLE && isAttachedToWindow
        if (running) invalidate()
    }

    private companion object {
        /** The greeting card's tilt, in degrees (the same 0.13 rad it's drawn at). */
        const val CARD_TILT = 7.45f
        /** Old painted bulbs: red, green, amber, blue and warm white, a little faded. */
        val BULBS = intArrayOf(Color.rgb(0xE8, 0x34, 0x24), Color.rgb(0x3A, 0xB0, 0x48), Color.rgb(0xFF, 0x9C, 0x2C),
            Color.rgb(0x3C, 0x6C, 0xE0), Color.rgb(0xFF, 0xE4, 0xB4))
        /** Mercury glass, faded: pink, teal, gold, red, powder blue, sage. */
        val BAUBLES = intArrayOf(Color.rgb(0xE0, 0x8A, 0x9C), Color.rgb(0x4C, 0xA8, 0xA8), Color.rgb(0xD8, 0xB0, 0x48),
            Color.rgb(0xC8, 0x38, 0x30), Color.rgb(0x8C, 0xA8, 0xD8), Color.rgb(0x9A, 0xC0, 0x7A))
    }
}

/** Sprigs of holly with berries tucked on the case's two bottom corners, at Christmas. */
class HollyCornersView(ctx: Context, private val size: Float = 1.1f) : CabinetView(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (40 * d).toInt())

    override fun onDraw(c: Canvas) {
        sprig(c, 14 * d, height - 6 * d, 1f)
        sprig(c, width - 14 * d, height - 6 * d, -1f)
    }

    private fun sprig(c: Canvas, x: Float, y: Float, dir: Float) {
        c.save(); c.translate(x, y); c.scale(dir * size, size)
        for ((ang, len) in listOf(-150f to 16f, -110f to 18f, -70f to 14f, -30f to 12f)) {
            c.save(); c.rotate(ang)
            val l = len * d; val wd = 4.6f * d
            path.reset(); path.moveTo(0f, 0f)
            for (i in 1..4) { val t = i / 4f; path.lineTo(t * l - 1.5f * d, -wd * (if (i % 2 == 0) 0.7f else 1f) * max(0.2f, sin(t * 3.14f))) }
            path.lineTo(l, 0f)
            for (i in 3 downTo 1) { val t = i / 4f; path.lineTo(t * l - 1.5f * d, wd * (if (i % 2 == 0) 0.7f else 1f) * max(0.2f, sin(t * 3.14f))) }
            path.close()
            fill.shader = LinearGradient(0f, -wd, l, wd, Color.rgb(0x2A, 0x5E, 0x2C), Color.rgb(0x0E, 0x2A, 0x12), Shader.TileMode.CLAMP)
            c.drawPath(path, fill)
            stroke.color = Color.argb(0x80, 0x9A, 0xC0, 0x7A); stroke.strokeWidth = 0.6f * d
            c.drawLine(0f, 0f, l - 1.5f * d, 0f, stroke)
            c.restore()
        }
        for ((dx, dy) in listOf(2f to -3f, 5f to -1f, 3f to 1.5f, 6.5f to -4f)) {
            val bx = dx * d; val by = dy * d
            fill.shader = RadialGradient(bx - 0.7f * d, by - 0.7f * d, 2.6f * d, intArrayOf(Color.rgb(0xFF, 0x9A, 0x8A), Color.rgb(0xC8, 0x18, 0x14), Color.rgb(0x6A, 0x08, 0x08)),
                floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(bx, by, 2.1f * d, fill)
        }
        fill.shader = null
        c.restore()
    }
}

/**
 * A slim string of small painted bulbs down both sides of the case (or lid) at Christmas,
 * just outside its edges in a gentle wave, so the whole stack is framed in light. Spans
 * the parent's full height, from [topGap] to [bottomGap] from its ends.
 */
class SideLightsView(ctx: Context, private val topGap: Float, private val bottomGap: Float, private val seed: Int) : CabinetView(ctx), MoodGlow {
    private class Bulb(val x: Float, val y: Float, val tilt: Float, val colour: Int, val speed: Float, val phase: Float, val lazy: Boolean, val dir: Float)

    private val bulbs = ArrayList<Bulb>()
    private val wires = ArrayList<Path>()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(0x1E, 0x2A, 0x18) }
    private val twist = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(0x3A, 0x4A, 0x2C) }
    private val bulbPath = Path()
    private val r = RectF()
    private var running = false

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        bulbs.clear(); wires.clear()
        wire.strokeWidth = 1.3f * d; twist.strokeWidth = 0.6f * d
        twist.pathEffect = android.graphics.DashPathEffect(floatArrayOf(2 * d, 2 * d), 0f)
        val L = 12 * d; val wd = 7.6f * d
        bulbPath.reset()
        bulbPath.moveTo(-wd * 0.32f, 0f)
        bulbPath.cubicTo(-wd * 0.62f, L * 0.35f, -wd * 0.55f, L * 0.78f, 0f, L)
        bulbPath.cubicTo(wd * 0.55f, L * 0.78f, wd * 0.62f, L * 0.35f, wd * 0.32f, 0f)
        bulbPath.close()
        val yTop = topGap; val yBot = h - bottomGap
        if (yBot <= yTop) return
        val rnd = Random(seed)
        var k = seed
        for ((edge, dir) in listOf(0f to -1f, w.toFloat() to 1f)) {
            // A gentle wave just outside the edge.
            fun xAt(y: Float) = edge + dir * (2.5f + 2.2f * sin((y - yTop) / (38 * d) * Math.PI.toFloat())) * d
            val p = Path(); p.moveTo(xAt(yTop), yTop)
            var y = yTop; while (y < yBot) { y = minOf(yBot, y + 2 * d); p.lineTo(xAt(y), y) }
            wires += p
            var by = yTop + 26 * d
            while (by < yBot - 14 * d) {
                bulbs += Bulb(xAt(by), by, dir * (0.9f + (rnd.nextFloat() - 0.5f) * 0.4f), COLOURS[k++ % COLOURS.size],
                    0.6f + rnd.nextFloat() * 0.9f, rnd.nextFloat() * 6.28f, rnd.nextInt(9) == 0, dir)
                by += 34 * d
            }
        }
    }

    private fun brightness(b: Bulb, time: Float): Float {
        var v = 0.8f + 0.2f * sin(time * b.speed + b.phase)
        if (b.lazy) v *= 0.75f + 0.25f * (0.5f + 0.5f * sin(time * 0.37f + b.phase * 2))
        return v.coerceIn(0f, 1f)
    }

    override fun onDraw(c: Canvas) {
        val time = SystemClock.uptimeMillis() / 1000f
        for (b in bulbs) {
            val v = brightness(b, time); val hx = b.x + b.dir * 6 * d; val hy = b.y + 5 * d
            fill.shader = RadialGradient(hx, hy, 10 * d, intArrayOf(alpha(b.colour, (0x8C * v).toInt()), alpha(b.colour, (0x2E * v).toInt()), alpha(b.colour, 0)),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(hx, hy, 10 * d, fill)
        }
        fill.shader = null
        for (p in wires) { c.drawPath(p, wire); c.drawPath(p, twist) }
        for (b in bulbs) {
            val v = brightness(b, time)
            c.save(); c.translate(b.x, b.y); c.scale(0.72f, 0.72f); c.rotate(Math.toDegrees(-b.tilt.toDouble()).toFloat())
            fill.shader = LinearGradient(-2 * d, 0f, 2 * d, 0f, intArrayOf(Color.rgb(0x10, 0x18, 0x0C), Color.rgb(0x3C, 0x4C, 0x30), Color.rgb(0x0C, 0x12, 0x08)), null, Shader.TileMode.CLAMP)
            r.set(-2 * d, -0.5f * d, 2 * d, 3.5f * d); c.drawRoundRect(r, 0.8f * d, 0.8f * d, fill)
            c.translate(0f, 3.2f * d)
            val hot = Radio.mix(b.colour, Color.WHITE, 0.55f * v); val dark = Radio.mix(b.colour, Color.BLACK, 0.55f)
            fill.shader = RadialGradient(0f, 4.5f * d, 6 * d, intArrayOf(Radio.mix(dark, hot, v), Radio.mix(dark, b.colour, 0.4f + 0.6f * v), dark),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(bulbPath, fill)
            fill.shader = null; fill.color = Color.argb(0x72, 255, 255, 255); c.drawCircle(-1.5f * d, 3.5f * d, 0.9f * d, fill)
            c.restore()
        }
        if (running) postInvalidateDelayed(70)
    }

    private fun alpha(c: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    override fun glows(): List<Glow> = bulbs.map { b ->
        val hx = b.x + b.dir * 6 * d; val hy = b.y + 5 * d
        Glow(RectF(hx - 4 * d, hy - 4 * d, hx + 4 * d, hy + 4 * d), b.colour, 0.6f)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); running = visibility == VISIBLE; invalidate() }
    override fun onDetachedFromWindow() { running = false; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(v: android.view.View, visibility: Int) {
        super.onVisibilityChanged(v, visibility)
        running = visibility == VISIBLE && isAttachedToWindow
        if (running) invalidate()
    }

    private companion object {
        val COLOURS = intArrayOf(Color.rgb(0xE8, 0x34, 0x24), Color.rgb(0x3A, 0xB0, 0x48), Color.rgb(0xFF, 0x9C, 0x2C),
            Color.rgb(0x3C, 0x6C, 0xE0), Color.rgb(0xFF, 0xE4, 0xB4))
    }
}
