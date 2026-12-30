package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.LiveBackdrop
import com.example.model.LrcParser
import com.example.model.LyricAlign
import com.example.model.LyricFontStyle
import com.example.model.LyricLine
import com.example.model.LyricRenderType
import com.example.model.WallpaperSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shared high-craft Android Canvas renderer powering:
 * 1) LyricLiveWallpaperService (full touchable live wallpaper)
 * 2) Studio & Style live preview views
 * 3) LyricsOverlayService (transparent touch-through lyrics layer over REAndroid / other walls)
 *
 * Supports both Classic Glow (with TTML word-level karaoke highlights) and
 * authentic Brat lyrics type inspired by https://github.com/Jalpan04/brat-text-generator.
 */
class LyricSceneRenderer(
    private val context: Context,
    private val transparentBackground: Boolean = false
) {
    private data class TouchRipple(
        var x: Float,
        var y: Float,
        var radius: Float,
        var maxRadius: Float,
        var alpha: Float,
        var color: Int,
        var strokeWidth: Float
    )

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var alpha: Float,
        var life: Float,
        var maxLife: Float,
        var color: Int,
        var isBurst: Boolean = false
    )

    private data class BokehOrb(
        var x: Float,
        var y: Float,
        var radius: Float,
        var speedY: Float,
        var driftX: Float,
        var phase: Float,
        var color: Int,
        var baseAlpha: Float
    )

    private val rng = Random(42)
    private val ripples = mutableListOf<TouchRipple>()
    private val burstParticles = mutableListOf<Particle>()
    private val ambientStars = mutableListOf<Particle>()
    private val bokehOrbs = mutableListOf<BokehOrb>()

    private var initializedDims = false
    private var lastWidth = 0
    private var lastHeight = 0
    private var timeSec = 0f
    private var ambientRippleTimer = 0f

    private var pointerX = -1f
    private var pointerY = -1f
    private var pointerActive = false
    private var parallaxOffset = 0.5f

    private var smoothActiveIndex = -1f
    private var lastLineId = -1
    private var lineChangeAge = 1f

    private val typefaceCache = mutableMapOf<LyricFontStyle, Typeface>()
    private var loadedCustomUri: String? = null
    private var customBitmap: Bitmap? = null
    private var cachedBackdropRes: Int = 0
    private var cachedBackdropBitmap: Bitmap? = null

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dimPaint = Paint()
    private val bratCardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bitmapSrcRect = Rect()
    private val bitmapDstRect = RectF()
    private val bratCardRect = RectF()
    private val auroraPath = Path()

    private val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val lyricGlowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val bratTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private val cyan = Color.parseColor("#5CE1E6")
    private val amber = Color.parseColor("#FFB86B")
    private val violet = Color.parseColor("#9D8CFF")
    private val mint = Color.parseColor("#5BE4A8")
    private val deepObsidian = Color.parseColor("#080B13")

    init {
        initAmbientPools()
    }

    private fun initAmbientPools() {
        ambientStars.clear()
        repeat(72) {
            ambientStars.add(
                Particle(
                    x = rng.nextFloat(),
                    y = rng.nextFloat(),
                    vx = (rng.nextFloat() - 0.5f) * 0.008f,
                    vy = -0.005f - rng.nextFloat() * 0.015f,
                    size = 1.2f + rng.nextFloat() * 3.0f,
                    alpha = 0.25f + rng.nextFloat() * 0.65f,
                    life = rng.nextFloat() * 6f,
                    maxLife = 4f + rng.nextFloat() * 4f,
                    color = when (rng.nextInt(4)) {
                        0 -> cyan
                        1 -> violet
                        2 -> Color.WHITE
                        else -> amber
                    }
                )
            )
        }

        bokehOrbs.clear()
        repeat(18) {
            bokehOrbs.add(
                BokehOrb(
                    x = rng.nextFloat(),
                    y = rng.nextFloat(),
                    radius = 0.045f + rng.nextFloat() * 0.11f,
                    speedY = 0.012f + rng.nextFloat() * 0.025f,
                    driftX = (rng.nextFloat() - 0.5f) * 0.018f,
                    phase = rng.nextFloat() * (PI.toFloat() * 2f),
                    color = when (rng.nextInt(3)) {
                        0 -> cyan
                        1 -> violet
                        else -> amber
                    },
                    baseAlpha = 0.10f + rng.nextFloat() * 0.18f
                )
            )
        }
    }

    fun setParallaxOffset(offset: Float) {
        parallaxOffset = offset.coerceIn(0f, 1f)
    }

    fun onTouch(x: Float, y: Float, isDrag: Boolean, intensity: Float) {
        pointerX = x
        pointerY = y
        pointerActive = true
        if (transparentBackground || intensity <= 0.01f) return

        val baseMax = max(lastWidth, lastHeight) * 0.28f
        if (!isDrag) {
            ripples.add(
                TouchRipple(
                    x = x,
                    y = y,
                    radius = 12f,
                    maxRadius = baseMax * (0.75f + 0.35f * intensity),
                    alpha = 0.85f * intensity,
                    color = cyan,
                    strokeWidth = 5f
                )
            )
            ripples.add(
                TouchRipple(
                    x = x,
                    y = y,
                    radius = 2f,
                    maxRadius = baseMax * 0.55f * (0.75f + 0.35f * intensity),
                    alpha = 0.65f * intensity,
                    color = amber,
                    strokeWidth = 2.5f
                )
            )
            spawnBurst(x, y, (14 * intensity).toInt().coerceAtLeast(4))
        } else if (ripples.size < 22 && rng.nextFloat() < 0.45f) {
            ripples.add(
                TouchRipple(
                    x = x,
                    y = y,
                    radius = 8f,
                    maxRadius = baseMax * 0.45f * intensity,
                    alpha = 0.55f * intensity,
                    color = if (rng.nextBoolean()) cyan else violet,
                    strokeWidth = 3f
                )
            )
            spawnBurst(x, y, (3 * intensity).toInt().coerceAtLeast(1))
        }

        if (ripples.size > 26) ripples.removeAt(0)
        if (burstParticles.size > 90) burstParticles.subList(0, burstParticles.size - 90).clear()
    }

    fun onTouchRelease() {
        pointerActive = false
    }

    private fun spawnBurst(x: Float, y: Float, count: Int) {
        repeat(count) {
            val angle = rng.nextFloat() * (PI.toFloat() * 2f)
            val speed = 60f + rng.nextFloat() * 210f
            burstParticles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    size = 3f + rng.nextFloat() * 6f,
                    alpha = 0.9f,
                    life = 0f,
                    maxLife = 0.55f + rng.nextFloat() * 0.7f,
                    color = when (rng.nextInt(3)) {
                        0 -> cyan
                        1 -> amber
                        else -> Color.WHITE
                    },
                    isBurst = true
                )
            )
        }
    }

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        deltaSec: Float,
        settings: WallpaperSettings,
        lines: List<LyricLine>,
        positionMs: Long,
        trackTitle: String,
        trackArtist: String,
        isPlaying: Boolean
    ) {
        if (width <= 0 || height <= 0) return
        val dt = deltaSec.coerceIn(0.001f, 0.08f)
        timeSec += dt * if (isPlaying) 1.0f else 0.55f

        if (!initializedDims || width != lastWidth || height != lastHeight) {
            lastWidth = width
            lastHeight = height
            initializedDims = true
        }

        updateEffects(dt, width.toFloat(), height.toFloat(), settings.backdrop, settings.touchIntensity.factor)

        val useSolidBratBg = !transparentBackground &&
            settings.renderType == LyricRenderType.BRAT &&
            settings.bratSolidBackground

        if (transparentBackground) {
            canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        } else if (useSolidBratBg) {
            drawSolidBratBackground(canvas, width, height, settings)
        } else {
            drawBackdrop(canvas, width, height, settings)
            val dimAlpha = (settings.dimOverlay * 255f).toInt().coerceIn(0, 220)
            if (dimAlpha > 0) {
                dimPaint.color = Color.argb(dimAlpha, 6, 9, 16)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
            }
        }

        if (settings.renderType == LyricRenderType.BRAT) {
            drawBratLyricsOverlay(
                canvas = canvas,
                width = width,
                height = height,
                dt = dt,
                settings = settings,
                lines = lines,
                positionMs = positionMs,
                trackTitle = trackTitle,
                trackArtist = trackArtist,
                solidMode = useSolidBratBg
            )
        } else {
            drawClassicLyricsOverlay(
                canvas = canvas,
                width = width,
                height = height,
                dt = dt,
                settings = settings,
                lines = lines,
                positionMs = positionMs,
                trackTitle = trackTitle,
                trackArtist = trackArtist
            )
        }
    }

    private fun drawSolidBratBackground(
        canvas: Canvas,
        width: Int,
        height: Int,
        settings: WallpaperSettings
    ) {
        val bgColor = settings.bratTheme.bgHex.toInt()
        val contrastColor = settings.bratTheme.textHex.toInt()
        canvas.drawColor(bgColor)

        // Subtle interactive touch ripples matching the Brat palette contrast
        ripples.forEach { r ->
            ripplePaint.color = withAlpha(contrastColor, (r.alpha * 60f).toInt())
            ripplePaint.strokeWidth = r.strokeWidth * 0.85f
            canvas.drawCircle(r.x, r.y, r.radius, ripplePaint)
        }
        burstParticles.forEach { p ->
            particlePaint.color = withAlpha(contrastColor, (p.alpha * 70f).toInt())
            canvas.drawCircle(p.x, p.y, p.size * 0.7f, particlePaint)
        }
    }

    private fun updateEffects(dt: Float, w: Float, h: Float, backdrop: LiveBackdrop, touchFactor: Float) {
        if (!transparentBackground && backdrop == LiveBackdrop.WATER_RIPPLES) {
            ambientRippleTimer += dt
            if (ambientRippleTimer > 1.85f) {
                ambientRippleTimer = 0f
                ripples.add(
                    TouchRipple(
                        x = w * (0.18f + rng.nextFloat() * 0.64f),
                        y = h * (0.18f + rng.nextFloat() * 0.64f),
                        radius = 10f,
                        maxRadius = max(w, h) * 0.24f,
                        alpha = 0.34f,
                        color = cyan,
                        strokeWidth = 2.6f
                    )
                )
            }
        }

        val ripIter = ripples.iterator()
        while (ripIter.hasNext()) {
            val r = ripIter.next()
            r.radius += (r.maxRadius - r.radius) * (dt * 2.2f) + dt * 55f
            r.alpha -= dt * 0.55f
            if (r.alpha <= 0.01f || r.radius >= r.maxRadius) {
                ripIter.remove()
            }
        }

        val burstIter = burstParticles.iterator()
        while (burstIter.hasNext()) {
            val p = burstIter.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                burstIter.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= 0.96f
                p.vy *= 0.96f
                p.alpha = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
            }
        }

        ambientStars.forEach { s ->
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.life += dt
            if (s.y < -0.05f) {
                s.y = 1.05f
                s.x = rng.nextFloat()
            }
            if (s.x < -0.05f) s.x = 1.05f
            if (s.x > 1.05f) s.x = -0.05f

            if (pointerActive && touchFactor > 0f && lastWidth > 0 && lastHeight > 0) {
                val px = s.x * w
                val py = s.y * h
                val dx = pointerX - px
                val dy = pointerY - py
                val dist = hypot(dx, dy).coerceAtLeast(24f)
                if (dist < 280f) {
                    val pull = (1f - dist / 280f) * 0.08f * touchFactor * dt
                    s.x += (dx / dist) * pull
                    s.y += (dy / dist) * pull
                }
            }
        }

        bokehOrbs.forEach { orb ->
            orb.y -= orb.speedY * dt
            orb.x += (orb.driftX + sin(timeSec * 0.5f + orb.phase) * 0.008f) * dt
            if (orb.y < -orb.radius - 0.1f) {
                orb.y = 1.0f + orb.radius + 0.08f
                orb.x = rng.nextFloat()
            }
            if (orb.x < -0.2f) orb.x = 1.2f
            if (orb.x > 1.2f) orb.x = -0.2f
        }
    }

    private fun drawBackdrop(canvas: Canvas, width: Int, height: Int, settings: WallpaperSettings) {
        val w = width.toFloat()
        val h = height.toFloat()
        val density = context.resources.displayMetrics.density
        val parallaxPx = (parallaxOffset - 0.5f) * 38f * density

        when (settings.backdrop) {
            LiveBackdrop.WATER_RIPPLES -> {
                drawResBackdrop(canvas, width, height, R.drawable.img_backdrop_ripples, 0.42f, parallaxPx)
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.argb(150, 4, 24, 34),
                        Color.argb(175, 5, 13, 24),
                        Color.argb(190, 4, 30, 38)
                    ),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                bgPaint.shader = null

                for (i in 0..2) {
                    val cy = h * (0.25f + i * 0.25f) + sin(timeSec * 0.65f + i * 1.4f) * h * 0.05f
                    val cx = w * (0.5f + cos(timeSec * 0.4f + i) * 0.16f) + parallaxPx * 0.4f
                    val rad = max(w, h) * 0.36f
                    orbPaint.shader = RadialGradient(
                        cx, cy, rad,
                        intArrayOf(Color.argb(38, 92, 225, 230), Color.TRANSPARENT),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(cx, cy, rad, orbPaint)
                }
                orbPaint.shader = null
            }

            LiveBackdrop.HOLO_BEAMS -> {
                drawResBackdrop(canvas, width, height, R.drawable.img_backdrop_holo, 0.48f, parallaxPx)
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.argb(150, 14, 13, 38),
                        Color.argb(180, 9, 12, 24),
                        Color.argb(165, 26, 16, 48)
                    ),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                bgPaint.shader = null

                ribbonPaint.strokeWidth = 24f * density
                for (i in 0..3) {
                    val shift = ((timeSec * 0.07f + i * 0.27f) % 1.4f) - 0.2f
                    val startX = -w * 0.2f + shift * w * 1.2f + parallaxPx * (0.3f + i * 0.15f)
                    val color = if (i % 2 == 0) cyan else violet
                    ribbonPaint.color = withAlpha(color, if (i % 2 == 0) 30 else 26)
                    canvas.drawLine(startX, h * 1.05f, startX + w * 0.55f, -h * 0.05f, ribbonPaint)
                }

                bokehOrbs.forEach { orb ->
                    val ox = orb.x * w + parallaxPx * (orb.radius * 3f)
                    val oy = orb.y * h
                    val r = orb.radius * min(w, h)
                    val pulse = 0.85f + 0.15f * sin(timeSec * 1.4f + orb.phase)
                    orbPaint.shader = RadialGradient(
                        ox, oy, r * pulse,
                        intArrayOf(
                            withAlpha(orb.color, (orb.baseAlpha * 255).toInt()),
                            withAlpha(orb.color, (orb.baseAlpha * 90).toInt()),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(ox, oy, r * pulse, orbPaint)
                }
                orbPaint.shader = null
            }

            LiveBackdrop.COSMIC_DRIFT -> {
                drawResBackdrop(canvas, width, height, R.drawable.img_backdrop_cosmic, 0.56f, parallaxPx)
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.argb(115, 7, 10, 22),
                        Color.argb(165, 5, 8, 17),
                        Color.argb(125, 16, 8, 30)
                    ),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                bgPaint.shader = null

                ambientStars.forEach { s ->
                    val sx = (s.x * w + parallaxPx * (s.size * 0.25f) + w) % w
                    val sy = s.y * h
                    val twinkle = 0.55f + 0.45f * sin(timeSec * 2.1f + s.life)
                    particlePaint.color = withAlpha(s.color, (s.alpha * twinkle * 220f).toInt())
                    canvas.drawCircle(sx, sy, s.size * density * 0.6f, particlePaint)
                }
            }

            LiveBackdrop.AURORA_SILK -> {
                drawResBackdrop(canvas, width, height, R.drawable.img_backdrop_aurora, 0.45f, parallaxPx)
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.argb(135, 5, 14, 24),
                        Color.argb(160, 8, 11, 20),
                        Color.argb(145, 7, 20, 24)
                    ),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                bgPaint.shader = null

                val ribbonColors = intArrayOf(mint, cyan, violet, amber)
                for (band in 0 until 4) {
                    auroraPath.reset()
                    val baseY = h * (0.28f + band * 0.14f)
                    val amp = h * (0.045f + band * 0.008f)
                    val freq = 1.6f + band * 0.35f
                    val steps = 28
                    for (step in 0..steps) {
                        val t = step.toFloat() / steps
                        val x = t * w
                        var y = baseY + sin(t * PI * freq + timeSec * (0.55f + band * 0.12f) + band).toFloat() * amp
                        if (pointerActive && settings.touchIntensity.factor > 0f) {
                            val dist = hypot(x - pointerX, y - pointerY)
                            val maxInf = min(w, h) * 0.45f
                            if (dist < maxInf) {
                                val influence = (1f - dist / maxInf) * 58f * settings.touchIntensity.factor
                                y += if (pointerY > y) influence * 0.55f else -influence * 0.55f
                            }
                        }
                        if (step == 0) auroraPath.moveTo(x, y) else auroraPath.lineTo(x, y)
                    }
                    ribbonPaint.strokeWidth = (28f - band * 4f) * density
                    ribbonPaint.color = withAlpha(ribbonColors[band], 44)
                    canvas.drawPath(auroraPath, ribbonPaint)

                    ribbonPaint.strokeWidth = 3f * density
                    ribbonPaint.color = withAlpha(ribbonColors[band], 110)
                    canvas.drawPath(auroraPath, ribbonPaint)
                }
            }

            LiveBackdrop.CUSTOM_PHOTO -> {
                val bmp = getOrLoadCustomPhoto(settings.customPhotoUri)
                if (bmp != null) {
                    drawCenterCropBitmap(canvas, bmp, width, height, 1.0f, parallaxPx * 0.5f)
                } else {
                    canvas.drawColor(deepObsidian)
                    drawResBackdrop(canvas, width, height, R.drawable.img_backdrop_cosmic, 0.55f, parallaxPx)
                }
            }
        }

        if (settings.backdrop != LiveBackdrop.COSMIC_DRIFT) {
            ambientStars.take(36).forEach { s ->
                val sx = s.x * w
                val sy = s.y * h
                val twinkle = 0.4f + 0.6f * sin(timeSec * 1.5f + s.life)
                particlePaint.color = withAlpha(s.color, (s.alpha * twinkle * 110f).toInt())
                canvas.drawCircle(sx, sy, s.size * density * 0.45f, particlePaint)
            }
        }

        ripples.forEach { r ->
            ripplePaint.color = withAlpha(r.color, (r.alpha * 235f).toInt())
            ripplePaint.strokeWidth = r.strokeWidth * (0.45f + 0.55f * r.alpha)
            canvas.drawCircle(r.x, r.y, r.radius, ripplePaint)
        }

        burstParticles.forEach { p ->
            particlePaint.color = withAlpha(p.color, (p.alpha * 255f).toInt())
            canvas.drawCircle(p.x, p.y, p.size * (0.5f + 0.5f * p.alpha), particlePaint)
        }
    }

    private fun drawResBackdrop(
        canvas: Canvas,
        width: Int,
        height: Int,
        resId: Int,
        alpha: Float,
        parallaxPx: Float
    ) {
        if (cachedBackdropRes != resId || cachedBackdropBitmap == null) {
            cachedBackdropBitmap?.recycle()
            cachedBackdropRes = resId
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            cachedBackdropBitmap = runCatching {
                BitmapFactory.decodeResource(context.resources, resId, opts)
            }.getOrNull()
        }
        val bmp = cachedBackdropBitmap ?: run {
            canvas.drawColor(deepObsidian)
            return
        }
        drawCenterCropBitmap(canvas, bmp, width, height, alpha, parallaxPx * 0.35f)
    }

    private fun getOrLoadCustomPhoto(uriStr: String?): Bitmap? {
        if (uriStr.isNullOrBlank()) {
            customBitmap?.recycle()
            customBitmap = null
            loadedCustomUri = null
            return null
        }
        if (loadedCustomUri == uriStr && customBitmap != null) return customBitmap
        customBitmap?.recycle()
        loadedCustomUri = uriStr
        customBitmap = runCatching {
            val uri = Uri.parse(uriStr)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1280, 2240)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
        return customBitmap
    }

    private fun calculateInSampleSize(rawW: Int, rawH: Int, reqW: Int, reqH: Int): Int {
        var inSample = 1
        if (rawH > reqH || rawW > reqW) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while (halfH / inSample >= reqH && halfW / inSample >= reqW) {
                inSample *= 2
            }
        }
        return inSample.coerceAtLeast(1)
    }

    private fun drawCenterCropBitmap(
        canvas: Canvas,
        bmp: Bitmap,
        viewW: Int,
        viewH: Int,
        alpha: Float,
        offsetX: Float
    ) {
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        if (bw <= 0f || bh <= 0f) return
        val scale = max(viewW / bw, viewH / bh) * 1.06f
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (viewW - drawW) / 2f + offsetX.coerceIn(-viewW * 0.03f, viewW * 0.03f)
        val top = (viewH - drawH) / 2f
        bitmapSrcRect.set(0, 0, bmp.width, bmp.height)
        bitmapDstRect.set(left, top, left + drawW, top + drawH)
        bitmapPaint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bmp, bitmapSrcRect, bitmapDstRect, bitmapPaint)
    }

    /**
     * Authentic Brat lyrics renderer inspired by https://github.com/Jalpan04/brat-text-generator:
     * lowercase condensed Arial-Narrow aesthetic, signature low-res soft blur,
     * Brat Green / White / Black theme, plus real-time word-by-word reveal for LRC.RED TTML tracks.
     */
    private fun drawBratLyricsOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        dt: Float,
        settings: WallpaperSettings,
        lines: List<LyricLine>,
        positionMs: Long,
        trackTitle: String,
        trackArtist: String,
        solidMode: Boolean
    ) {
        val density = context.resources.displayMetrics.density
        val scaledDensity = context.resources.displayMetrics.scaledDensity
        val effectivePos = (positionMs + settings.lyricOffsetMs).coerceAtLeast(0L)

        val displayText: String = if (lines.isEmpty()) {
            if (trackTitle.isNotBlank()) trackTitle.lowercase() else "brat lyrics ready"
        } else {
            val activeIdx = LrcParser.findActiveIndex(lines, effectivePos).coerceIn(0, lines.lastIndex)
            if (activeIdx != lastLineId) {
                lastLineId = activeIdx
                lineChangeAge = 0f
            } else {
                lineChangeAge += dt
            }
            val activeLine = lines[activeIdx]
            if (settings.bratWordByWord && activeLine.hasWordTiming) {
                val wordIdx = LrcParser.findActiveWordIndex(activeLine, effectivePos)
                    .coerceIn(0, activeLine.words.lastIndex)
                activeLine.words.take(wordIdx + 1).joinToString(" ") { it.text }.lowercase()
            } else {
                activeLine.text.lowercase()
            }
        }

        val sizeFactor = (width / (390f * density)).coerceIn(0.60f, 1.38f)
        val wordCount = displayText.split(Regex("\\s+")).size
        val autoScale = when {
            wordCount <= 2 -> 1.48f
            wordCount <= 4 -> 1.24f
            wordCount <= 7 -> 1.06f
            else -> 0.90f
        }
        val textPx = (settings.textSizeSp * autoScale * scaledDensity * sizeFactor)
            .coerceIn(18f * scaledDensity * 0.7f, 72f * scaledDensity)

        val baseTypeface = getTypeface(LyricFontStyle.NARROW)
        val horizontalPad = (26f * density).coerceAtMost(width * 0.10f)
        val maxTextWidth = (width - horizontalPad * 2f).toInt().coerceAtLeast(100)

        val align = when (settings.align) {
            LyricAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            LyricAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            LyricAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val fgColor = settings.bratTheme.textHex.toInt()
        val bgColor = settings.bratTheme.bgHex.toInt()
        val blurPx = settings.bratBlurAmount.coerceIn(0f, 1f) * 3.8f * density * sizeFactor

        bratTextPaint.apply {
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            textSize = textPx
            textScaleX = 0.85f
            letterSpacing = -0.025f
            color = fgColor
            clearShadowLayer()
            maskFilter = if (blurPx > 0.35f) {
                BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            } else {
                null
            }
        }

        val layout = buildStaticLayout(displayText, bratTextPaint, maxTextWidth, align, lineMult = 0.96f)
        val anchorY = height * settings.verticalPosition
        val topY = (anchorY - layout.height / 2f).coerceIn(height * 0.08f, height * 0.90f - layout.height)

        // When layered over a live touchable scene or REAndroid Live Wallpaper, frame inside an authentic
        // Brat card badge so the signature #8ACE00 green / black / white look pops with 100% contrast
        if (!solidMode) {
            val cardPadX = 20f * density * sizeFactor
            val cardPadY = 16f * density * sizeFactor
            var minX = Float.MAX_VALUE
            var maxX = 0f
            for (i in 0 until layout.lineCount) {
                minX = min(minX, layout.getLineLeft(i))
                maxX = max(maxX, layout.getLineRight(i))
            }
            val safeLeft = (horizontalPad + minX - cardPadX).coerceAtLeast(14f * density)
            val safeRight = (horizontalPad + maxX + cardPadX).coerceAtMost(width - 14f * density)
            bratCardRect.set(safeLeft, topY - cardPadY, safeRight, topY + layout.height + cardPadY)
            bratCardPaint.color = withAlpha(bgColor, if (transparentBackground) 232 else 238)
            bratCardPaint.setShadowLayer(20f * density, 0f, 6f * density, Color.argb(120, 0, 0, 0))
            canvas.drawRect(bratCardRect, bratCardPaint)
            bratCardPaint.clearShadowLayer()
        }

        canvas.save()
        canvas.translate(horizontalPad, topY)
        layout.draw(canvas)
        canvas.restore()

        bratTextPaint.maskFilter = null

        if (trackTitle.isNotBlank() && !transparentBackground && solidMode) {
            metaPaint.typeface = getTypeface(LyricFontStyle.NARROW)
            metaPaint.textSize = (11f * scaledDensity * sizeFactor).coerceIn(10f, 28f)
            metaPaint.color = withAlpha(fgColor, 145)
            metaPaint.clearShadowLayer()
            val caption = if (trackArtist.isNotBlank()) "$trackTitle — $trackArtist" else trackTitle
            val capLayout = buildStaticLayout(caption.lowercase(), metaPaint, maxTextWidth, align)
            canvas.save()
            canvas.translate(horizontalPad, (height - capLayout.height - 20f * density))
            capLayout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawClassicLyricsOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        dt: Float,
        settings: WallpaperSettings,
        lines: List<LyricLine>,
        positionMs: Long,
        trackTitle: String,
        trackArtist: String
    ) {
        val scaledDensity = context.resources.displayMetrics.scaledDensity
        val density = context.resources.displayMetrics.density
        val horizontalPad = (26f * density).coerceAtMost(width * 0.12f)
        val maxTextWidth = (width - horizontalPad * 2f).toInt().coerceAtLeast(120)

        val typeface = getTypeface(settings.fontStyle)
        val align = when (settings.align) {
            LyricAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            LyricAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            LyricAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val effectivePos = (positionMs + settings.lyricOffsetMs).coerceAtLeast(0L)

        if (lines.isEmpty()) {
            val basePx = (settings.textSizeSp * 0.85f * scaledDensity).coerceIn(18f, 64f)
            lyricPaint.typeface = typeface
            lyricPaint.textSize = basePx
            lyricPaint.color = Color.argb(210, 232, 240, 252)
            lyricPaint.setShadowLayer(16f * settings.glowIntensity, 0f, 3f, withAlpha(cyan, 140))

            val message = if (trackTitle.isNotBlank()) trackTitle else "Ready for live lyrics"
            val sub = if (trackArtist.isNotBlank()) trackArtist else "Play music or search LRC.RED / LRCLIB"
            val layout = buildStaticLayout(message, lyricPaint, maxTextWidth, align)
            val centerY = height * settings.verticalPosition - layout.height / 2f

            canvas.save()
            canvas.translate(horizontalPad, centerY)
            layout.draw(canvas)
            canvas.restore()

            metaPaint.typeface = getTypeface(LyricFontStyle.JETBRAINS)
            metaPaint.textSize = 11.5f * scaledDensity
            metaPaint.color = Color.argb(175, 148, 224, 232)
            metaPaint.setShadowLayer(8f, 0f, 2f, Color.argb(160, 0, 0, 0))
            val subLayout = buildStaticLayout(sub, metaPaint, maxTextWidth, align)
            canvas.save()
            canvas.translate(horizontalPad, centerY + layout.height + 12f * density)
            subLayout.draw(canvas)
            canvas.restore()
            return
        }

        val activeIdx = LrcParser.findActiveIndex(lines, effectivePos).coerceIn(0, lines.lastIndex)
        if (activeIdx != lastLineId) {
            lastLineId = activeIdx
            lineChangeAge = 0f
        } else {
            lineChangeAge += dt
        }
        smoothActiveIndex = if (smoothActiveIndex < 0f) {
            activeIdx.toFloat()
        } else {
            smoothActiveIndex + (activeIdx - smoothActiveIndex) * (1f - kotlin.math.exp(-dt * 8.5f))
        }

        val contextRadius = when (settings.visibleContextLines) {
            1 -> 0
            5 -> 2
            else -> 1
        }

        val sizeFactor = (width / (390f * density)).coerceIn(0.62f, 1.35f)
        val activePx = settings.textSizeSp * scaledDensity * sizeFactor
        val anchorY = height * settings.verticalPosition
        val lineGap = (14f * density) * sizeFactor

        val activeLine = lines[activeIdx]
        val entryLift = (1f - (lineChangeAge / 0.34f).coerceIn(0f, 1f)) * 12f * density
        val activeAlpha = (0.72f + 0.28f * (lineChangeAge / 0.28f).coerceIn(0f, 1f))

        // Build word-highlighted SpannableString when LRC.RED TTML word timestamps exist
        val activeCharSeq: CharSequence = if (activeLine.hasWordTiming) {
            val activeWordIdx = LrcParser.findActiveWordIndex(activeLine, effectivePos)
            val joined = activeLine.words.joinToString(" ") { it.text }
            val span = SpannableString(joined)
            var cursor = 0
            activeLine.words.forEachIndexed { idx, w ->
                val end = (cursor + w.text.length).coerceAtMost(joined.length)
                val color = when {
                    idx < activeWordIdx -> Color.argb((activeAlpha * 255f).toInt(), 248, 251, 255)
                    idx == activeWordIdx -> amber
                    else -> Color.argb(150, 200, 214, 234)
                }
                if (end > cursor) {
                    span.setSpan(ForegroundColorSpan(color), cursor, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                cursor = end + 1
            }
            span
        } else {
            activeLine.text
        }

        lyricPaint.typeface = typeface
        lyricPaint.textSize = activePx
        lyricPaint.color = Color.argb((activeAlpha * 255f).toInt().coerceIn(0, 255), 248, 251, 255)
        val glowRadius = (20f * settings.glowIntensity * density).coerceAtLeast(1f)
        lyricPaint.setShadowLayer(
            glowRadius,
            0f,
            2f * density,
            if (settings.glowIntensity > 0.08f) {
                withAlpha(cyan, (170f * settings.glowIntensity).toInt())
            } else {
                Color.argb(180, 0, 0, 0)
            }
        )

        val activeLayout = buildStaticLayout(activeCharSeq, lyricPaint, maxTextWidth, align)
        val activeTop = anchorY - activeLayout.height / 2f + entryLift

        if (settings.glowIntensity > 0.15f) {
            lyricGlowPaint.set(lyricPaint)
            lyricGlowPaint.color = withAlpha(cyan, (56f * settings.glowIntensity * activeAlpha).toInt())
            lyricGlowPaint.setShadowLayer(
                glowRadius * 1.45f,
                0f,
                0f,
                withAlpha(amber, (95f * settings.glowIntensity).toInt())
            )
            canvas.save()
            canvas.translate(horizontalPad, activeTop)
            buildStaticLayout(activeLine.text, lyricGlowPaint, maxTextWidth, align).draw(canvas)
            canvas.restore()
        }

        canvas.save()
        canvas.translate(horizontalPad, activeTop)
        activeLayout.draw(canvas)
        canvas.restore()

        var cursorTop = activeTop - lineGap
        for (offset in 1..contextRadius) {
            val idx = activeIdx - offset
            if (idx < 0) break
            val frac = 1f - (offset.toFloat() / (contextRadius + 1.15f))
            lyricPaint.textSize = activePx * (0.64f + 0.14f * frac)
            lyricPaint.color = Color.argb((frac * 155f).toInt().coerceIn(30, 175), 196, 210, 232)
            lyricPaint.setShadowLayer(8f * density, 0f, 2f * density, Color.argb(150, 0, 0, 0))
            val layout = buildStaticLayout(lines[idx].text, lyricPaint, maxTextWidth, align)
            cursorTop -= layout.height
            if (cursorTop > height * 0.04f) {
                canvas.save()
                canvas.translate(horizontalPad, cursorTop)
                layout.draw(canvas)
                canvas.restore()
            }
            cursorTop -= lineGap * 0.85f
        }

        var cursorBottom = activeTop + activeLayout.height + lineGap
        for (offset in 1..contextRadius) {
            val idx = activeIdx + offset
            if (idx > lines.lastIndex) break
            val frac = 1f - (offset.toFloat() / (contextRadius + 1.15f))
            lyricPaint.textSize = activePx * (0.64f + 0.14f * frac)
            lyricPaint.color = Color.argb((frac * 165f).toInt().coerceIn(35, 185), 208, 222, 240)
            lyricPaint.setShadowLayer(8f * density, 0f, 2f * density, Color.argb(150, 0, 0, 0))
            val layout = buildStaticLayout(lines[idx].text, lyricPaint, maxTextWidth, align)
            if (cursorBottom + layout.height < height * 0.94f) {
                canvas.save()
                canvas.translate(horizontalPad, cursorBottom)
                layout.draw(canvas)
                canvas.restore()
            }
            cursorBottom += layout.height + lineGap * 0.85f
        }

        if (trackTitle.isNotBlank() && !transparentBackground) {
            val metaText = if (trackArtist.isNotBlank()) "$trackTitle  •  $trackArtist" else trackTitle
            metaPaint.typeface = getTypeface(LyricFontStyle.JETBRAINS)
            metaPaint.textSize = (10.5f * scaledDensity * sizeFactor).coerceIn(10f, 34f)
            metaPaint.color = withAlpha(amber, 200)
            metaPaint.setShadowLayer(6f * density, 0f, 1.5f * density, Color.argb(165, 0, 0, 0))
            val metaLayout = buildStaticLayout(metaText.uppercase(), metaPaint, maxTextWidth, align)
            val metaTop = (cursorTop - metaLayout.height - 6f * density).coerceAtLeast(18f * density)
            if (metaTop < activeTop - 16f * density) {
                canvas.save()
                canvas.translate(horizontalPad, metaTop)
                metaLayout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment,
        lineMult: Float = 1.12f
    ): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(2f, lineMult)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, align, lineMult, 2f, false)
        }
    }

    private fun getTypeface(style: LyricFontStyle): Typeface {
        return typefaceCache.getOrPut(style) {
            val resId = when (style) {
                LyricFontStyle.PLAYFAIR -> R.font.playfair_display
                LyricFontStyle.JAKARTA -> R.font.plus_jakarta_sans
                LyricFontStyle.SPACE -> R.font.space_grotesk
                LyricFontStyle.JETBRAINS -> R.font.jetbrains_mono
                LyricFontStyle.NARROW -> R.font.archivo_narrow
            }
            runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    fun release() {
        customBitmap?.recycle()
        customBitmap = null
        cachedBackdropBitmap?.recycle()
        cachedBackdropBitmap = null
    }
}
