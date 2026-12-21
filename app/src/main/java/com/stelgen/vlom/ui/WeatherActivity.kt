package com.stelgen.vlom.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.stelgen.vlom.R
import com.stelgen.vlom.shell.SectionTints
import com.stelgen.vlom.sound.SoundEngine
import com.stelgen.vlom.sound.SoundMap
import com.stelgen.vlom.weather.GeoPlace
import com.stelgen.vlom.weather.WeatherApi
import com.stelgen.vlom.weather.WeatherSnapshot
import kotlin.concurrent.thread
import kotlin.math.sin
import kotlin.random.Random

/**
 * R-10.6: экран погоды в стиле Vista MCE (вистовый фон Aurora, стеклянные
 * строки) + живая анимация текущих условий в духе iOS Weather:
 *
 *  Ясно   — пульсирующее солнце с вращающимися лучами (ночью — луна + мерцание
 *           звёзд), Переменная/Пасмурно — плывущие облака, Морось/Дождь —
 *           косой дождь под облачной каймой, Снег — качающиеся снежинки,
 *           Туман — ползущие полосы дымки, Гроза — дождь + вспышки.
 *
 * Данные — Open-Meteo (S3.1): текущая температура, описание WMO,
 * 5 дней min/max (строки MCE), смена города — диалог.
 */
class WeatherActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView
    private lateinit var current: TextView
    private lateinit var daily: TextView
    private lateinit var animView: WeatherAnimView

    private var place: GeoPlace? = null
    private val sounds = SoundEngine(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("vlom_weather", MODE_PRIVATE)
        setContentView(buildUi())
        sounds.loadAll()
        sounds.play(SoundMap.UiEvent.PAGE_ENTER)
        resolvePlaceAndLoad()
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(64), px(48), px(64), px(48))
        }
        MceStyle.aurora(root, section = SectionTints.WEATHER).let { root.background = it }

        val header = TextView(this).apply {
            text = getString(R.string.weather_title)
            textSize = 40f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@WeatherActivity, FontLoader.Style.SEMIBOLD)
            setPadding(0, 0, 0, px(24))
        }
        root.addView(header)

        status = TextView(this).apply {
            textSize = 24f
            setTextColor(0xFF9DB6D6.toInt())
            typeface = FontLoader.get(this@WeatherActivity)
        }
        root.addView(status)

        animView = WeatherAnimView(this)
        root.addView(
            animView,
            LinearLayout.LayoutParams(WRAP, px(220)).apply { topMargin = px(16) },
        )

        current = TextView(this).apply {
            textSize = 72f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = FontLoader.get(this@WeatherActivity, FontLoader.Style.SEMIBOLD)
            setPadding(0, px(16), 0, 0)
        }
        root.addView(current)

        daily = TextView(this).apply {
            textSize = 24f
            setTextColor(0xFFCFE0F5.toInt())
            typeface = FontLoader.get(this@WeatherActivity)
            setPadding(0, px(24), 0, 0)
        }
        root.addView(daily)

        val changeBtn = Button(this).apply {
            text = getString(R.string.weather_change_city)
            textSize = 20f
            setOnClickListener { promptCity() }
        }
        root.addView(changeBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = px(32) })

        return root
    }

    private fun resolvePlaceAndLoad() {
        val savedCity = prefs.getString(KEY_CITY, null)
        thread {
            try {
                val resolved = savedCity?.let { WeatherApi.geocode(it) }
                    ?: run {
                        val ip = WeatherApi.locateByIp()
                        if (ip.city.isNotBlank()) {
                            GeoPlace(ip.city, ip.latitude, ip.longitude, "")
                        } else {
                            WeatherApi.geocode("Москва") // безопасный дефолт
                        }
                    }
                place = resolved
                val snapshot = resolved?.let { WeatherApi.forecast(it) }
                runOnUiThread {
                    status.text = resolved?.let { "${it.name}, ${it.country}".trimEnd(',', ' ') }
                        ?: getString(R.string.weather_no_city)
                    render(snapshot)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = getString(R.string.weather_offline)
                    current.text = getString(R.string.weather_no_data)
                    daily.text = ""
                }
            }
        }
    }

    private fun render(snapshot: WeatherSnapshot?) {
        if (snapshot == null) {
            current.text = getString(R.string.weather_no_data)
            daily.text = ""
            animView.setCondition(0, isDay = true)
            return
        }
        current.text = getString(
            R.string.weather_current_fmt,
            snapshot.temperatureC.toInt().toString(),
            snapshot.description(),
        )
        val min = snapshot.dailyMinC.take(5).map { it.toInt() }
        val max = snapshot.dailyMaxC.take(5).map { it.toInt() }
        daily.text = if (min.size == max.size && min.isNotEmpty()) {
            getString(
                R.string.weather_days_fmt,
                min.zip(max).joinToString("  ") { "${it.second}° / ${it.first}°" },
            )
        } else ""
        animView.setCondition(snapshot.weatherCode, snapshot.isDay, min, max)
    }

    private fun promptCity() {
        val input = EditText(this).apply {
            hint = getString(R.string.weather_city_hint)
            setSingleLine(true)
        }
        AlertDialogs.confirm(
            this, getString(R.string.weather_dialog_title), input
        ) {
            val city = input.text.toString().trim()
            if (city.isNotEmpty()) {
                prefs.edit().putString(KEY_CITY, city).apply()
                resolvePlaceAndLoad()
            }
        }
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    private fun px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    companion object {
        private const val KEY_CITY = "city"
        private const val WRAP = ViewGroup.LayoutParams.MATCH_PARENT
    }
}

/** Мини-хелпер диалогов (без XML-разметки). */
object AlertDialogs {
    fun confirm(activity: Activity, title: String, view: View, onOk: () -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(view)
            .setPositiveButton(R.string.btn_ok) { _, _ -> onOk() }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
}

/**
 * R-10.6: Canvas-анимация условий (iOS-стиль детализация). Чистый View —
 * бесконечный ValueAnimator ~24к/с не нужен: 30 fps через постанимацию.
 */
class WeatherAnimView(context: android.content.Context) : View(context) {

    enum class Kind { SUN, CLOUDS, RAIN, SNOW, FOG, STORM }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var kind = Kind.SUN
    private var isDay = true
    private var t = 0f

    // частицы (детерминированы seed-ом)
    private val rnd = Random(42)
    private val drops = List(64) { Triple(rnd.nextFloat(), rnd.nextFloat(), 0.35f + rnd.nextFloat() * 0.65f) }
    private val flakes = List(48) { Triple(rnd.nextFloat(), rnd.nextFloat(), 0.5f + rnd.nextFloat() * 0.8f) }
    private val stars = List(40) { Triple(rnd.nextFloat(), rnd.nextFloat() * 0.7f, rnd.nextFloat()) }

    // мини-график 5 дней
    private var mins: List<Int> = emptyList()
    private var maxs: List<Int> = emptyList()
    private var grow = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 30_000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = android.view.animation.LinearInterpolator()
        addUpdateListener { a ->
            t = a.animatedValue as Float
            if (grow < 1f) grow = (grow + 0.03f).coerceAtMost(1f)
            postInvalidateOnAnimation()
        }
        start()
    }

    fun setCondition(code: Int, isDay: Boolean, min: List<Int> = emptyList(), max: List<Int> = emptyList()) {
        this.isDay = isDay
        mins = min
        maxs = max
        grow = 0f
        kind = when {
            code in 95..99 -> Kind.STORM
            code in 71..86 || code == 77 -> Kind.SNOW
            code in 51..67 -> Kind.RAIN
            code in 45..48 -> Kind.FOG
            code in 2..3 -> Kind.CLOUDS
            else -> Kind.SUN
        }
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val barW = 44f * resources.displayMetrics.density
        val barsX = w - maxs.size * barW - 8f

        when (kind) {
            Kind.SUN -> if (isDay) sun(canvas, w, h) else moon(canvas, w, h)
            Kind.CLOUDS -> clouds(canvas, w, h)
            Kind.RAIN -> { clouds(canvas, w, h); rain(canvas, w, h) }
            Kind.SNOW -> { clouds(canvas, w, h); snow(canvas, w, h) }
            Kind.FOG -> fog(canvas, w, h)
            Kind.STORM -> { clouds(canvas, w, h, dark = true); rain(canvas, w, h); flash(canvas, w, h) }
        }
        bars(canvas, barsX, h, barW)
    }

    // --- условия ---

    private fun sun(canvas: Canvas, w: Float, h: Float) {
        val cx = w * 0.22f
        val cy = h * 0.45f
        val r = h * 0.16f
        // лучи — вращающиеся штрихи
        paint.color = 0x66FFD54F.toInt()
        paint.strokeWidth = 5f
        val rays = 12
        for (i in 0 until rays) {
            val a = t * 2f * Math.PI.toFloat() + i * (2f * Math.PI.toFloat() / rays)
            val r1 = r * 1.35f
            val r2 = r * (1.8f + 0.12f * sin(t * 6.28f + i))
            canvas.drawLine(cx + r1 * sin(a), cy - r1 * kotlin.math.cos(a), cx + r2 * sin(a), cy - r2 * kotlin.math.cos(a), paint)
        }
        // ядро — пульс
        val pr = r * (1f + 0.06f * sin(t * 6.28f))
        paint.color = 0xFFFFC93C.toInt()
        canvas.drawCircle(cx, cy, pr, paint)
        paint.color = 0x55FFE082.toInt()
        canvas.drawCircle(cx, cy, pr * 1.6f, paint)
    }

    private fun moon(canvas: Canvas, w: Float, h: Float) {
        paint.color = 0x88FFFFFF.toInt()
        stars.forEach { s ->
            val a = 0.35f + 0.65f * Math.abs(sin(t * 6.28f + s.third * 6.28f))
            paint.alpha = (255 * a).toInt().coerceIn(0, 255)
            canvas.drawCircle(w * s.first, h * s.second, 3f, paint)
        }
        paint.alpha = 255
        val cx = w * 0.22f
        val cy = h * 0.45f
        val r = h * 0.14f
        paint.color = 0xFFE8ECF5.toInt()
        canvas.drawCircle(cx, cy, r, paint)
        paint.color = 0xFF06142E.toInt()
        canvas.drawCircle(cx + r * 0.45f, cy - r * 0.25f, r * 0.92f, paint)
    }

    private fun clouds(canvas: Canvas, w: Float, h: Float, dark: Boolean = false) {
        val base = if (dark) 0xFF54677A.toInt() else 0xFFB9C7D8.toInt()
        val hh = h * 0.62f
        listOf(0.10f, 0.42f, 0.72f).forEachIndexed { i, phase ->
            val cx = ((t + phase) % 1f) * (w * 1.4f) - w * 0.2f
            val cy = hh * (0.5f + 0.12f * i)
            val r = h * (0.13f + 0.03f * i)
            paint.color = base
            canvas.drawCircle(cx, cy, r, paint)
            canvas.drawCircle(cx + r * 0.9f, cy + r * 0.2f, r * 0.75f, paint)
            canvas.drawCircle(cx - r * 0.9f, cy + r * 0.25f, r * 0.65f, paint)
        }
    }

    private fun rain(canvas: Canvas, w: Float, h: Float) {
        paint.color = 0x99A7C7E8.toInt()
        paint.strokeWidth = 3f
        drops.forEach { d ->
            val x = w * d.first
            val y = ((t * 1.5f + d.second) % 1f) * h
            val len = h * 0.06f * d.third
            canvas.drawLine(x, y, x - len * 0.25f, y + len, paint)
        }
    }

    private fun snow(canvas: Canvas, w: Float, h: Float) {
        paint.color = 0xE8FFFFFF.toInt()
        flakes.forEach { f ->
            val x = w * f.first + w * 0.03f * sin(t * 6.28f * (1f + f.third) + f.second * 12f)
            val y = ((t * 0.8f + f.second) % 1f) * h
            canvas.drawCircle(x, y, 3.5f * f.third, paint)
        }
    }

    private fun fog(canvas: Canvas, w: Float, h: Float) {
        for (i in 0 until 4) {
            val alpha = 0x30
            val y = h * (0.18f + 0.17f * i)
            val off = ((t * (0.6f + 0.2f * i)) % 1f) * w * 2f - w
            paint.shader = LinearGradient(
                off, y, off + w * 0.7f, y,
                alpha shl 24, alpha shl 24, Shader.TileMode.CLAMP,
            )
            paint.color = 0x30B9C7D8.toInt()
            canvas.drawRoundRect(
                off, y, off + w * 0.7f, y + h * 0.07f,
                h * 0.035f, h * 0.035f, paint,
            )
        }
        paint.shader = null
    }

    private fun flash(canvas: Canvas, w: Float, h: Float) {
        val u = t * 3f % 1f
        if (u < 0.06f) {
            paint.color = 0x59FFFFFF.toInt()
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }

    private fun bars(canvas: Canvas, barsX: Float, h: Float, barW: Float) {
        if (maxs.isEmpty() || mins.size != maxs.size) return
        val lo = mins.min()
        val hi = maxs.max()
        val span = (hi - lo).coerceAtLeast(1)
        val chartH = h * 0.45f
        val baseY = h * 0.86f
        maxs.forEachIndexed { i, m ->
            val x = barsX + i * barW
            val fullH = ((m - lo).toFloat() / span) * chartH
            val barH = fullH * grow
            paint.color = 0x66FFC93C.toInt()
            canvas.drawRoundRect(x, baseY - barH, x + barW * 0.72f, baseY, 8f, 8f, paint)
            paint.color = 0x6682B4FF.toInt()
            val minH = ((mins[i] - lo).toFloat() / span) * chartH * grow
            canvas.drawRoundRect(x, baseY - minH, x + barW * 0.72f, baseY, 8f, 8f, paint)
            paint.color = 0xFFFFFFFF.toInt()
            paint.textSize = 20f
            canvas.drawText(m.toString() + "°", x, baseY - barH - 10f, paint)
        }
    }
}
