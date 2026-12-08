package com.notxgamer.camerax

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class PerfMode { LOW, BALANCED, HIGH }

/** User settings, persisted in SharedPreferences. Call save() after changes. */
class AppSettings(ctx: Context) {
    private val sp = ctx.getSharedPreferences("camerax_settings", Context.MODE_PRIVATE)

    var perf by mutableStateOf(
        runCatching { PerfMode.valueOf(sp.getString("perf", "BALANCED")!!) }.getOrDefault(PerfMode.BALANCED)
    )
    var lightTheme by mutableStateOf(sp.getBoolean("light", false))
    var grid by mutableStateOf(sp.getBoolean("grid", false))
    var horizonLevel by mutableStateOf(sp.getBoolean("horizon", true))
    var horizonLock by mutableStateOf(sp.getBoolean("hlock", false))
    var fps60 by mutableStateOf(sp.getBoolean("fps60", false))
    var uhd by mutableStateOf(sp.getBoolean("uhd", false))
    var stabilize by mutableStateOf(sp.getBoolean("stab", true))
    var recordAudio by mutableStateOf(sp.getBoolean("audio", true))
    var timerSec by mutableIntStateOf(sp.getInt("timer", 0))
    var intervalSec by mutableIntStateOf(sp.getInt("interval", 3))
    var filter by mutableIntStateOf(sp.getInt("filter", 0))
    var onlineFilter by mutableStateOf(sp.getString("onlineFilter", "") ?: "")
    var brightness by mutableFloatStateOf(sp.getFloat("bright", 0f))
    var contrast by mutableFloatStateOf(sp.getFloat("contrast", 1f))
    var saturation by mutableFloatStateOf(sp.getFloat("sat", 1f))
    var lutOn by mutableStateOf(sp.getBoolean("lut", false))
    var beauty by mutableStateOf(sp.getBoolean("beauty", false))
    var beautyLevel by mutableFloatStateOf(sp.getFloat("beautyLvl", 0.75f))
    var portraitBlur by mutableFloatStateOf(sp.getFloat("portraitBlur", 0.7f))
    var jpegQuality by mutableIntStateOf(sp.getInt("jpegQ", 95))
    var shutterSound by mutableStateOf(sp.getBoolean("sound", true))
    var haptics by mutableStateOf(sp.getBoolean("haptics", true))
    var mirrorFront by mutableStateOf(sp.getBoolean("mirror", true))
    var keepOriginal by mutableStateOf(sp.getBoolean("keepOrig", true))
    var aiStrength by mutableFloatStateOf(sp.getFloat("aiStrength", 0.6f))
    var autoSubjectFocus by mutableStateOf(sp.getBoolean("subjFocus", true))
    var fullPreview by mutableStateOf(sp.getBoolean("fullPreview", false))
    var aiEnabled by mutableStateOf(sp.getBoolean("aiOn", false))
    var aiLocal by mutableStateOf(sp.getBoolean("aiLocal", true))
    var lensId by mutableIntStateOf(sp.getInt("lensId", 0))
    var videoPortrait by mutableStateOf(sp.getBoolean("videoPortrait", false))
    var aiProvider by mutableStateOf(sp.getString("aiProvider", "AUTO") ?: "AUTO")

    fun save() {
        sp.edit()
            .putString("perf", perf.name)
            .putBoolean("light", lightTheme).putBoolean("grid", grid)
            .putBoolean("horizon", horizonLevel).putBoolean("hlock", horizonLock)
            .putBoolean("fps60", fps60).putBoolean("uhd", uhd).putBoolean("stab", stabilize)
            .putBoolean("audio", recordAudio)
            .putInt("timer", timerSec).putInt("interval", intervalSec)
            .putInt("filter", filter).putString("onlineFilter", onlineFilter)
            .putFloat("bright", brightness).putFloat("contrast", contrast).putFloat("sat", saturation)
            .putBoolean("lut", lutOn).putBoolean("beauty", beauty).putFloat("beautyLvl", beautyLevel)
            .putFloat("portraitBlur", portraitBlur).putInt("jpegQ", jpegQuality)
            .putBoolean("sound", shutterSound).putBoolean("haptics", haptics)
            .putBoolean("mirror", mirrorFront).putBoolean("keepOrig", keepOriginal)
            .putFloat("aiStrength", aiStrength).putBoolean("subjFocus", autoSubjectFocus).putBoolean("fullPreview", fullPreview)
            .putInt("lensId", lensId).putBoolean("videoPortrait", videoPortrait)
            .putBoolean("aiOn", aiEnabled).putBoolean("aiLocal", aiLocal).putString("aiProvider", aiProvider)
            .apply()
    }

    /** Max long side (px) for photos that go through software post-processing. */
    val maxProcessSide: Int
        get() = when (perf) { PerfMode.LOW -> 2048; PerfMode.BALANCED -> 3264; PerfMode.HIGH -> 4160 }
}
