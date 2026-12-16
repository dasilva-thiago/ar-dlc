package io.github.dasilvathiago.ardlc.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.dasilvathiago.ardlc.control.Settings
import io.github.dasilvathiago.ardlc.control.StateStore
import io.github.dasilvathiago.ardlc.control.Stored
import io.github.dasilvathiago.ardlc.protocol.AcState
import io.github.dasilvathiago.ardlc.protocol.ElectraAc
import io.github.dasilvathiago.ardlc.protocol.FanSpeed
import io.github.dasilvathiago.ardlc.protocol.Mode

/** Guarda tudo em SharedPreferences. Valores inválidos voltam ao padrão em vez de travar o app. */
class PrefsStateStore(context: Context) : StateStore {
    private val prefs = context.getSharedPreferences("ar_estado_v2", Context.MODE_PRIVATE)

    override fun load(): Stored = Stored(
        state = prefs.readState("s_") ?: AcState(),
        lastSent = prefs.readState("last_"),
        settings = Settings(
            heatEnabled = prefs.getBoolean("heat_enabled", false),
            guidedTestDone = prefs.getBoolean("guided_done", false),
        ),
    )

    override fun save(stored: Stored) {
        prefs.edit {
            writeState("s_", stored.state)
            val last = stored.lastSent
            if (last == null) remove("last_power") else writeState("last_", last)
            putBoolean("heat_enabled", stored.settings.heatEnabled)
            putBoolean("guided_done", stored.settings.guidedTestDone)
        }
    }

    private fun SharedPreferences.readState(p: String): AcState? {
        if (!contains(p + "power")) return null
        val turbo = getBoolean(p + "turbo", false)
        return AcState(
            power = getBoolean(p + "power", false),
            mode = enumOr(getString(p + "mode", null), Mode.COOL),
            temperature = getInt(p + "temp", 18).coerceIn(ElectraAc.MIN_TEMP, ElectraAc.MAX_TEMP),
            fan = enumOr(getString(p + "fan", null), FanSpeed.AUTO),
            swingVertical = getBoolean(p + "swing_v", true),
            swingHorizontal = getBoolean(p + "swing_h", false),
            turbo = turbo,
            quiet = getBoolean(p + "quiet", false) && !turbo,
            clean = getBoolean(p + "clean", false),
        )
    }

    private fun SharedPreferences.Editor.writeState(p: String, s: AcState) {
        putBoolean(p + "power", s.power)
        putString(p + "mode", s.mode.name)
        putInt(p + "temp", s.temperature)
        putString(p + "fan", s.fan.name)
        putBoolean(p + "swing_v", s.swingVertical)
        putBoolean(p + "swing_h", s.swingHorizontal)
        putBoolean(p + "turbo", s.turbo)
        putBoolean(p + "quiet", s.quiet)
        putBoolean(p + "clean", s.clean)
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback
}
