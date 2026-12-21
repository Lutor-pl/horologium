/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.I18n
import android.content.Context
import androidx.compose.ui.graphics.Path
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import com.lutor.horologium.shared.HJson
import java.io.DataInputStream
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Stadt aus Natural Earth: Name (deutsch), Land, Zeitzone, Länge, Breite, Rang (1 = sehr wichtig). */
@Serializable
data class City(
    val n: String, val c: String, val z: String, val x: Double, val y: Double, val r: Int, val p: Long,
    val l: Map<String, String> = emptyMap(), val k: String = "",
) {
    /** Name in der Gerätesprache (Deutsch ist die Basis, sonst Übersetzung oder Englisch). */
    val name: String get() = I18n.lang.let { if (it == "de") n else l[it] ?: l["en"] ?: n }
    /** Land in der Gerätesprache – über den ISO-Code, den Android selbst übersetzt. */
    val country: String get() = if (k.isNotEmpty()) java.util.Locale("", k).getDisplayCountry(java.util.Locale.getDefault()) else c
}

/** Ort aus GeoNames (ab 15.000 Einwohnern) – nur für die Beschriftung „wo ich bin“. */
data class Place(val name: String, val x: Double, val y: Double)

object WorldData {
    @Volatile private var places: List<Place>? = null
    fun places(ctx: Context): List<Place> = places ?: synchronized(this) {
        places ?: java.util.zip.GZIPInputStream(ctx.resources.openRawResource(R.raw.world_places)).bufferedReader().useLines { lines ->
            lines.mapNotNull { l -> val f = l.split('\t'); if (f.size < 3) null else Place(f[0], f[1].toDouble(), f[2].toDouble()) }.toList()
        }.also { places = it }
    }

    @Volatile private var cities: List<City>? = null
    @Volatile private var land: Path? = null
    @Volatile private var borders: Path? = null

    fun cities(ctx: Context): List<City> = cities ?: synchronized(this) {
        cities ?: ctx.resources.openRawResource(com.lutor.horologium.shared.R.raw.world_cities).bufferedReader().use {
            HJson.decodeFromString(ListSerializer(City.serializer()), it.readText())
        }.filter { runCatching { ZoneId.of(it.z) }.isSuccess }.also { cities = it }
    }

    /** Pfade in Kartenkoordinaten: x = Länge + 180 (0…360), y = 90 − Breite (0…180). */
    fun land(ctx: Context): Path = land ?: synchronized(this) { land ?: read(ctx, R.raw.world_land, true).also { land = it } }
    fun borders(ctx: Context): Path = borders ?: synchronized(this) { borders ?: read(ctx, R.raw.world_borders, false).also { borders = it } }

    private fun read(ctx: Context, res: Int, close: Boolean): Path {
        val p = Path()
        DataInputStream(ctx.resources.openRawResource(res).buffered()).use { d ->
            val n = d.readInt()
            repeat(n) {
                val c = d.readInt()
                for (i in 0 until c) {
                    val x = d.readShort() / 100f + 180f
                    val y = 90f - d.readShort() / 100f
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                if (close) p.close()
            }
        }
        return p
    }

    /** Nachtseite der Erde als Pfad (Kartenkoordinaten). */
    fun nightPath(now: Instant = Instant.now()): Path {
        val z = now.atZone(ZoneId.of("UTC"))
        val doy = z.dayOfYear
        val g = 2 * PI / 365.0 * (doy - 1 + (z.hour - 12) / 24.0)
        val dec = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val eq = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val lon0 = -((z.hour * 60 + z.minute + z.second / 60.0) + eq - 720) / 4
        val p = Path()
        var first = true
        var lon = -180.0
        while (lon <= 180.0) {
            val lat = Math.toDegrees(atan(-cos(Math.toRadians(lon - lon0)) / tan(dec)))
            val x = (lon + 180).toFloat(); val y = (90 - lat).toFloat()
            if (first) { p.moveTo(x, y); first = false } else p.lineTo(x, y)
            lon += 2.0
        }
        val edgeY = if (dec < 0) 0f else 180f   // Nordwinter: Nacht liegt nördlich der Linie
        p.lineTo(360f, edgeY); p.lineTo(0f, edgeY); p.close()
        return p
    }

    fun localTime(zone: String, now: Instant = Instant.now()): ZonedDateTime = now.atZone(ZoneId.of(zone))

    /** "−6 Std. · heute" usw. relativ zur Gerätezeit. */
    fun offsetText(zone: String, now: Instant = Instant.now()): String {
        val here = now.atZone(ZoneId.systemDefault())
        val there = now.atZone(ZoneId.of(zone))
        val diffMin = (there.offset.totalSeconds - here.offset.totalSeconds) / 60
        val h = diffMin / 60; val m = kotlin.math.abs(diffMin % 60)
        val off = when {
            diffMin == 0 -> T("Gleiche Zeit")
            m == 0 -> T("%s Std.", if (h > 0) "+$h" else "−${-h}")
            else -> T("%s Std.", (if (diffMin > 0) "+" else "−") + "${kotlin.math.abs(h)}:%02d".format(m))
        }
        val days = ChronoUnit.DAYS.between(here.toLocalDate(), there.toLocalDate())
        val day = when (days) { 0L -> T("heute"); 1L -> T("morgen"); -1L -> T("gestern"); else -> "" }
        return if (day.isEmpty()) off else "$off · $day"
    }

    /** Stadt der Gerätezeitzone (für die orange Markierung). */
    fun homeCity(ctx: Context): City? {
        val z = ZoneId.systemDefault().id
        return cities(ctx).filter { it.z == z }.minByOrNull { it.r * 100 - (it.p / 1_000_000).toInt() }
    }
}
