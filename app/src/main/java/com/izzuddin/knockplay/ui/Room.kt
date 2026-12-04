package com.izzuddin.knockplay.ui

import com.izzuddin.knockplay.Position
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A tiny isometric 3D engine for the apartment diorama. Plain Kotlin (no Android), so the same
 * code renders on the phone (Compose) and in desktop previews.
 *
 * The scene is made of lit boxes. The camera looks down from a corner, can be rotated (yaw) by
 * dragging and can zoom into one spot (detail view). Walls that face the camera are cut away,
 * like a dollhouse.
 */
object Room {

    class Box(
        val x0: Float, val x1: Float, val y0: Float, val y1: Float, val z0: Float, val z1: Float,
        val color: Int,
        val layer: Int = 2,          // 0 ground, 1 floor decals, 2 objects
        val wall: Int = 0,           // back wall: 1 = at x=0, 2 = at y=0 (hidden when it faces the camera)
        val glow: Int = 0,           // emissive colour (ARGB) when lights are on
        val shadow: Boolean = true,  // casts a soft contact shadow on the floor
    )

    /** Light: glow halo at (x,y,z) and a warm pool on the floor below. */
    class Light(val x: Float, val y: Float, val z: Float, val color: Int, val radius: Float, val pool: Float)

    const val W = 12f
    const val D = 9f
    const val H = 3.6f
    private const val PATH_Y = D + 1.5f

    private fun c(hex: Long) = hex.toInt()

    private val FLOOR = c(0xFF5A4A45)
    private val PATH = c(0xFF4A4E66)
    private val GRASS = c(0xFF27453F)
    private val WALL = c(0xFF4A4F6E)
    private val WALL_TOP = c(0xFF6A7096)
    private val RUG = c(0xFF27336B)
    private val SOFA = c(0xFF3F4F8A)
    private val SOFA_DARK = c(0xFF34437A)
    private val ARMCHAIR = c(0xFF8A6A4E)
    private val WOOD = c(0xFF6E5444)
    private val WOOD_DARK = c(0xFF4A3A34)
    private val WHITE = c(0xFFB9BDD2)
    private val COUNTER = c(0xFFD2D5E4)
    private val METAL = c(0xFF4C5272)
    private val SCREEN = c(0xFF151B36)
    private val PLANT = c(0xFF2E5C4A)
    private val POT = c(0xFF6A564C)
    private val JACKET = c(0xFF6A58A0)
    private val BOOKS = c(0xFF7A5A6A)
    private val ART = c(0xFF6A7AB0)
    private val LAMP = c(0xFFFFE2B0)

    val boxes: List<Box> = buildList {
        // garden strip + path along the front, for walking / running
        add(Box(-0.6f, W + 0.6f, D + 0.25f, D + 2.9f, -0.5f, -0.2f, GRASS, layer = 0, shadow = false))
        add(Box(-0.6f, W + 0.6f, PATH_Y - 0.55f, PATH_Y + 0.55f, -0.2f, -0.17f, PATH, layer = 0, shadow = false))
        // floor slab
        add(Box(-0.2f, W + 0.2f, -0.2f, D + 0.2f, -0.5f, 0f, FLOOR, layer = 0, shadow = false))

        // back walls (full height) and low front walls
        add(Box(-0.2f, 0f, -0.2f, D + 0.2f, 0f, H, WALL, wall = 1, shadow = false))
        add(Box(-0.2f, W + 0.2f, -0.2f, 0f, 0f, H, WALL, wall = 2, shadow = false))
        add(Box(W, W + 0.2f, -0.2f, D + 0.2f, 0f, 0.35f, WALL, shadow = false))
        add(Box(-0.2f, W + 0.2f, D, D + 0.2f, 0f, 0.35f, WALL, shadow = false))
        // partition between living room and study
        add(Box(7.2f, 7.4f, 0f, 3.4f, 0f, H, WALL, shadow = false))
        add(Box(7.2f, 7.4f, 5.6f, D, 0f, 1.1f, WALL, shadow = false))

        // ---- living room ----
        add(Box(1.0f, 6.4f, 2.4f, 7.0f, 0f, 0.03f, RUG, layer = 1, shadow = false))
        add(Box(1.5f, 5.5f, 0.15f, 0.95f, 0f, 0.75f, WOOD_DARK))                  // TV console
        add(Box(2.2f, 4.8f, 0.15f, 0.3f, 1.25f, 2.7f, SCREEN, glow = c(0x664F7BFF), shadow = false))
        add(Box(1.1f, 5.9f, 6.6f, 8.0f, 0f, 0.75f, SOFA))                        // sofa seat
        add(Box(1.1f, 5.9f, 8.0f, 8.6f, 0f, 1.6f, SOFA_DARK))                    // sofa back
        add(Box(1.1f, 1.6f, 6.6f, 8.0f, 0f, 1.1f, SOFA_DARK))
        add(Box(5.4f, 5.9f, 6.6f, 8.0f, 0f, 1.1f, SOFA_DARK))
        add(Box(2.7f, 4.5f, 4.1f, 5.2f, 0.45f, 0.6f, WOOD))                     // coffee table
        add(Box(2.8f, 2.95f, 4.2f, 4.35f, 0f, 0.45f, WOOD_DARK, shadow = false))
        add(Box(4.25f, 4.4f, 4.95f, 5.1f, 0f, 0.45f, WOOD_DARK, shadow = false))
        add(Box(3.3f, 3.6f, 4.5f, 4.8f, 0.6f, 0.85f, WHITE, shadow = false))       // mug
        add(Box(5.2f, 6.6f, 2.2f, 3.6f, 0f, 0.65f, ARMCHAIR))                    // armchair
        add(Box(6.1f, 6.6f, 2.2f, 3.6f, 0f, 1.3f, c(0xFF7A5C44)))
        add(Box(0.35f, 0.55f, 1.6f, 1.8f, 0f, 2.6f, METAL, shadow = false))       // floor lamp
        add(Box(0.15f, 0.75f, 1.4f, 2.0f, 2.6f, 3.0f, LAMP, glow = c(0xFFFFE2B0)))
        add(Box(0.2f, 0.9f, 7.9f, 8.6f, 0f, 0.7f, POT))                          // plant
        add(Box(0.1f, 1.0f, 7.8f, 8.7f, 0.7f, 1.5f, PLANT))
        add(Box(0.25f, 0.85f, 7.95f, 8.55f, 1.5f, 2.1f, c(0xFF356A55)))
        add(Box(0f, 0.45f, 3.6f, 6.0f, 0f, 2.2f, WOOD_DARK))                      // bookshelf on left wall
        add(Box(0.05f, 0.47f, 3.75f, 5.85f, 0.4f, 0.9f, BOOKS, shadow = false))
        add(Box(0.05f, 0.47f, 3.75f, 5.85f, 1.2f, 1.7f, c(0xFF5A6A8A), shadow = false))
        add(Box(5.6f, 6.8f, 0f, 0.05f, 1.6f, 2.6f, ART, shadow = false))          // wall art

        // ---- study (back right): desk with monitor and lamp ----
        add(Box(7.9f, 11.6f, 0.15f, 1.6f, 1.2f, 1.32f, WOOD))
        add(Box(8.0f, 8.15f, 0.25f, 1.5f, 0f, 1.2f, WOOD_DARK, shadow = false))
        add(Box(11.35f, 11.5f, 0.25f, 1.5f, 0f, 1.2f, WOOD_DARK, shadow = false))
        add(Box(8.9f, 10.7f, 0.25f, 0.38f, 1.6f, 2.6f, SCREEN, glow = c(0x554F7BFF), shadow = false))
        add(Box(9.7f, 9.85f, 0.38f, 0.55f, 1.32f, 1.6f, METAL, shadow = false))
        add(Box(11.05f, 11.25f, 0.4f, 0.6f, 1.32f, 2.0f, METAL, shadow = false))
        add(Box(10.9f, 11.4f, 0.4f, 0.9f, 2.0f, 2.2f, LAMP, glow = c(0xFFFFE2B0), shadow = false))
        add(Box(9.1f, 10.3f, 2.0f, 3.1f, 0.55f, 0.75f, METAL))                    // chair seat
        add(Box(9.1f, 10.3f, 2.9f, 3.15f, 0.75f, 1.8f, METAL, shadow = false))
        add(Box(9.6f, 9.8f, 2.4f, 2.6f, 0f, 0.55f, c(0xFF2E334A), shadow = false))
        add(Box(11.9f, 12.0f, 1.8f, 3.2f, 1.6f, 2.6f, ART, shadow = false))       // (hidden side art)

        // ---- kitchen island with stools (middle right) ----
        add(Box(8.4f, 11.3f, 4.2f, 5.5f, 0f, 1.4f, WHITE))
        add(Box(8.3f, 11.4f, 4.1f, 5.6f, 1.4f, 1.52f, COUNTER))
        add(Box(9.4f, 9.8f, 4.6f, 5.0f, 1.52f, 1.68f, c(0xFFB06A4A), shadow = false)) // fruit bowl
        for (sx in listOf(8.7f, 9.7f, 10.7f)) {
            add(Box(sx, sx + 0.55f, 5.9f, 6.45f, 0.9f, 1.02f, WOOD))
            add(Box(sx + 0.2f, sx + 0.35f, 6.1f, 6.25f, 0f, 0.9f, METAL, shadow = false))
        }
        // pendant light over the island
        add(Box(9.65f, 9.75f, 4.8f, 4.9f, 2.6f, H, METAL, shadow = false))
        add(Box(9.35f, 10.05f, 4.5f, 5.2f, 2.35f, 2.6f, LAMP, glow = c(0xFFFFE2B0), shadow = false))

        // ---- entry: mat, coat rack with jacket (front right) ----
        add(Box(10.1f, 11.7f, 7.6f, 8.8f, 0f, 0.03f, c(0xFF3A3A52), layer = 1, shadow = false))
        add(Box(11.25f, 11.45f, 7.0f, 7.2f, 0f, 3.0f, METAL))
        add(Box(10.95f, 11.75f, 6.7f, 7.5f, 0f, 0.1f, METAL, shadow = false))
        add(Box(11.0f, 11.55f, 6.55f, 7.65f, 1.4f, 2.8f, JACKET, shadow = false))
        add(Box(11.55f, 11.75f, 6.75f, 7.45f, 1.9f, 2.6f, c(0xFF7A68B0), shadow = false)) // pocket flap
    }

    val lights = listOf(
        Light(0.45f, 1.7f, 2.8f, c(0x88FFD8A0), 2.6f, 3.0f),     // floor lamp
        Light(11.15f, 0.65f, 2.1f, c(0x77FFD8A0), 1.6f, 1.8f),   // desk lamp
        Light(9.7f, 4.85f, 2.45f, c(0x88FFD8A0), 2.2f, 2.8f),    // pendant
        Light(3.5f, 0.3f, 2.0f, c(0x554F7BFF), 2.4f, 2.6f),      // TV
    )

    /** Where the phone marker goes for each detected position (x, y, z). */
    fun spot(p: Position, walkX: Float): FloatArray = when (p) {
        Position.TABLE -> floatArrayOf(8.6f, 1.0f, 1.34f)          // on the desk
        Position.HAND -> floatArrayOf(9.9f, 6.6f, 2.3f)            // held at the kitchen island
        Position.POCKET -> floatArrayOf(11.3f, 7.1f, 2.1f)         // in the jacket pocket
        Position.SITTING -> floatArrayOf(3.5f, 7.3f, 0.78f)        // on the sofa
        Position.WALKING, Position.RUNNING -> floatArrayOf(walkX, PATH_Y, -0.15f)
        Position.UNKNOWN -> floatArrayOf(W / 2, D / 2, 1.2f)
    }

    /** Camera focus (x, y) for the detail view of each position. */
    fun focus(p: Position, walkX: Float): FloatArray {
        val s = spot(p, walkX)
        return floatArrayOf(s[0], s[1])
    }

    val overview = floatArrayOf(W / 2, (D + 2.4f) / 2)

    fun walkX(seconds: Float, speed: Float): Float = -0.4f + (seconds * speed) % (W + 0.8f)

    fun footprints(walkX: Float, stride: Float, count: Int): List<FloatArray> = (1..count).map { i ->
        floatArrayOf(walkX - i * stride, PATH_Y + (if (i % 2 == 0) 0.22f else -0.22f), -0.16f, i.toFloat() / count)
    }

    // ---- rendering ---------------------------------------------------------------------------

    class Poly(val xs: FloatArray, val ys: FloatArray, val color: Int)
    class Glow(val x: Float, val y: Float, val r: Float, val color: Int)
    /** Elliptical light pool on the floor: centre, horizontal radius, vertical radius. */
    class Pool(val x: Float, val y: Float, val rx: Float, val ry: Float, val color: Int)
    class Frame(val polys: List<Poly>, val pools: List<Pool>, val overlay: List<Poly>, val glows: List<Glow>, val cam: Camera)

    /**
     * Orthographic camera. [zoom] 1 = whole apartment; larger zooms in on ([fx], [fy]).
     */
    class Camera(yaw: Float, width: Float, height: Float, zoom: Float = 1f, fx: Float = overview[0], fy: Float = overview[1]) {
        private val cosY = cos(yaw)
        private val sinY = sin(yaw)
        private val mx = overview[0]
        private val my = overview[1]
        val s: Float
        private val cx: Float
        private val cy: Float

        private fun ux(x: Float, y: Float) = (rx(x, y) - ry(x, y)) * 0.866f
        private fun uy(x: Float, y: Float, z: Float) = (rx(x, y) + ry(x, y)) * 0.5f - z * 0.95f

        init {
            // fit the whole model at zoom 1
            var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
            for (x in floatArrayOf(-0.6f, W + 0.6f)) for (y in floatArrayOf(-0.2f, D + 2.9f)) for (z in floatArrayOf(-0.5f, H)) {
                val a = ux(x, y); val b = uy(x, y, z)
                minX = min(minX, a); maxX = max(maxX, a); minY = min(minY, b); maxY = max(maxY, b)
            }
            val fit = min(width * 0.94f / (maxX - minX), height * 0.92f / (maxY - minY))
            s = fit * zoom
            // keep the focus point at the same place on screen while zooming
            val t = ((zoom - 1f) / 1.2f).coerceIn(0f, 1f)
            val ox = (minX + maxX) / 2 * (1 - t) + ux(fx, fy) * t
            val oy = (minY + maxY) / 2 * (1 - t) + uy(fx, fy, 1f) * t
            cx = width / 2 - ox * s
            cy = height / 2 - oy * s
        }

        fun rx(x: Float, y: Float) = (x - mx) * cosY - (y - my) * sinY
        fun ry(x: Float, y: Float) = (x - mx) * sinY + (y - my) * cosY
        fun sx(x: Float, y: Float, z: Float) = cx + ux(x, y) * s
        fun sy(x: Float, y: Float, z: Float) = cy + uy(x, y, z) * s
        fun depth(x: Float, y: Float) = rx(x, y) + ry(x, y)

        fun faces(nx: Float, ny: Float): Boolean {
            val rnx = nx * cosY - ny * sinY
            val rny = nx * sinY + ny * cosY
            return rnx + rny > 0.001f
        }
    }

    private val L = floatArrayOf(-0.4f, -0.3f, 0.87f).let { v ->
        val n = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); floatArrayOf(v[0] / n, v[1] / n, v[2] / n)
    }

    private fun shade(color: Int, nx: Float, ny: Float, nz: Float, light: Float): Int {
        val lambert = max(0f, nx * L[0] + ny * L[1] + nz * L[2])
        return scale(color, (0.5f + 0.55f * lambert) * light)
    }

    fun scale(color: Int, k: Float): Int {
        val a = (color ushr 24) and 0xFF
        val r = min(255, (((color shr 16) and 0xFF) * k).toInt())
        val g = min(255, (((color shr 8) and 0xFF) * k).toInt())
        val b = min(255, ((color and 0xFF) * k).toInt())
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun withAlpha(color: Int, a: Float) = ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or (color and 0xFFFFFF)

    /**
     * @param light 0 (lights off, night) .. 1 (lights on)
     */
    fun render(yaw: Float, width: Float, height: Float, light: Float, zoom: Float = 1f, fx: Float = overview[0], fy: Float = overview[1]): Frame {
        val cam = Camera(yaw, width, height, zoom, fx, fy)
        val k = 0.6f + 0.4f * light
        val polys = ArrayList<Poly>(600)
        val overlay = ArrayList<Poly>()
        fun quad(out: MutableList<Poly>, px: FloatArray, py: FloatArray, pz: FloatArray, color: Int) {
            out += Poly(FloatArray(4) { cam.sx(px[it], py[it], pz[it]) }, FloatArray(4) { cam.sy(px[it], py[it], pz[it]) }, color)
        }
        fun flat(out: MutableList<Poly>, x0: Float, x1: Float, y0: Float, y1: Float, z: Float, color: Int) =
            quad(out, floatArrayOf(x0, x1, x1, x0), floatArrayOf(y0, y0, y1, y1), floatArrayOf(z, z, z, z), color)

        val visible = boxes.filter { b ->
            when (b.wall) { 1 -> !cam.faces(-1f, 0f); 2 -> !cam.faces(0f, -1f); else -> true }
        }
        fun boxDepth(b: Box) = (cam.depth(b.x0, b.y0) + cam.depth(b.x1, b.y0) + cam.depth(b.x0, b.y1) + cam.depth(b.x1, b.y1)) / 4 +
            max(max(cam.depth(b.x0, b.y0), cam.depth(b.x1, b.y0)), max(cam.depth(b.x0, b.y1), cam.depth(b.x1, b.y1))) * 0.5f

        fun drawBox(b: Box) {
            val col = if (b.glow != 0) scale(b.color, 0.75f + 0.55f * light) else b.color
            val lk = if (b.glow != 0) 1f else k
            if (cam.faces(-1f, 0f)) quad(polys, floatArrayOf(b.x0, b.x0, b.x0, b.x0), floatArrayOf(b.y0, b.y1, b.y1, b.y0), floatArrayOf(b.z1, b.z1, b.z0, b.z0), shade(col, -1f, 0f, 0f, lk))
            if (cam.faces(1f, 0f)) quad(polys, floatArrayOf(b.x1, b.x1, b.x1, b.x1), floatArrayOf(b.y0, b.y1, b.y1, b.y0), floatArrayOf(b.z1, b.z1, b.z0, b.z0), shade(col, 1f, 0f, 0f, lk))
            if (cam.faces(0f, -1f)) quad(polys, floatArrayOf(b.x0, b.x1, b.x1, b.x0), floatArrayOf(b.y0, b.y0, b.y0, b.y0), floatArrayOf(b.z1, b.z1, b.z0, b.z0), shade(col, 0f, -1f, 0f, lk))
            if (cam.faces(0f, 1f)) quad(polys, floatArrayOf(b.x0, b.x1, b.x1, b.x0), floatArrayOf(b.y1, b.y1, b.y1, b.y1), floatArrayOf(b.z1, b.z1, b.z0, b.z0), shade(col, 0f, 1f, 0f, lk))
            val top = if (b.wall != 0) WALL_TOP else col
            flat(polys, b.x0, b.x1, b.y0, b.y1, b.z1, shade(top, 0f, 0f, 1f, lk))
        }

        // 1) ground layer
        visible.filter { it.layer == 0 }.sortedBy { boxDepth(it) }.forEach { drawBox(it) }
        // 2) floorboards
        val plank = withAlpha(0x000000, 0.10f)
        var py = 0.6f
        while (py < D) { quad(polys, floatArrayOf(0f, W, W, 0f), floatArrayOf(py, py, py + 0.03f, py + 0.03f), floatArrayOf(0.001f, 0.001f, 0.001f, 0.001f), plank); py += 0.6f }
        // 3) ambient occlusion where floor meets the back walls
        for (i in 0 until 4) {
            val a = withAlpha(0x000000, 0.10f - i * 0.022f); val w = 0.12f + i * 0.14f
            if (!cam.faces(-1f, 0f)) flat(polys, 0f, w, 0f, D, 0.002f, a)
            if (!cam.faces(0f, -1f)) flat(polys, 0f, W, 0f, w, 0.002f, a)
        }
        // 4) rugs / mats
        visible.filter { it.layer == 1 }.forEach { drawBox(it) }
        // 5) contact shadows under furniture
        for (b in visible) if (b.layer == 2 && b.shadow && b.wall == 0 && b.z0 < 0.05f) {
            for (i in 0 until 3) {
                val e = 0.08f + i * 0.12f
                flat(polys, b.x0 - e + 0.1f, b.x1 + e + 0.1f, b.y0 - e + 0.12f, b.y1 + e + 0.12f, 0.004f, withAlpha(0x000000, 0.12f - i * 0.03f))
            }
        }
        // 6) objects, far to near
        visible.filter { it.layer == 2 }.sortedBy { boxDepth(it) }.forEach { drawBox(it) }

        // windows on back walls
        val win = scale(c(0xFF6E86C8), 0.55f + 0.45f * light)
        if (!cam.faces(-1f, 0f)) quad(overlay, floatArrayOf(0.01f, 0.01f, 0.01f, 0.01f), floatArrayOf(6.4f, 7.9f, 7.9f, 6.4f), floatArrayOf(3.0f, 3.0f, 1.2f, 1.2f), win)
        if (!cam.faces(0f, -1f)) quad(overlay, floatArrayOf(7.9f, 11.2f, 11.2f, 7.9f), floatArrayOf(0.01f, 0.01f, 0.01f, 0.01f), floatArrayOf(3.3f, 3.3f, 2.8f, 2.8f), win)

        val pools = lights.map {
            Pool(cam.sx(it.x, it.y, 0f), cam.sy(it.x, it.y, 0f), it.pool * cam.s * 1.2247f, it.pool * cam.s * 0.7071f,
                withAlpha(it.color, ((it.color ushr 24) / 255f) * light * 0.8f))
        }
        val glows = lights.map {
            Glow(cam.sx(it.x, it.y, it.z), cam.sy(it.x, it.y, it.z), it.radius * cam.s,
                withAlpha(it.color, ((it.color ushr 24) / 255f) * light))
        }
        return Frame(polys, pools, overlay, glows, cam)
    }
}
