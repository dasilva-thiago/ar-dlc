package io.github.dasilvathiago.ardlc.tile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import io.github.dasilvathiago.ardlc.ArApp
import io.github.dasilvathiago.ardlc.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Bloco "Gelar com swing" nas Configurações rápidas. É uma ação, não um
 * interruptor: fica sempre inativo, porque o app não sabe o estado real do ar.
 * Usa a mesma fila de envio da tela.
 */
class CoolTileService : TileService() {
    private val controller get() = (application as ArApp).controller
    private var scope: CoroutineScope? = null

    override fun onCreate() {
        super.onCreate()
        scope = MainScope()
    }

    override fun onDestroy() {
        scope?.cancel()
        scope = null
        super.onDestroy()
    }

    override fun onStartListening() {
        super.onStartListening()
        render(null)
    }

    override fun onClick() {
        super.onClick()
        val c = controller
        if (!c.irAvailable) {
            render(null)
            return
        }
        val before = c.state.value.lastSend?.seq
        c.coolWithSwing()
        render("Enviando…")
        scope?.launch {
            val done = withTimeoutOrNull(5_000) {
                c.state.first { it.lastSend?.seq != before && !it.sending }
            }
            val last = done?.lastSend
            if (last == null || !last.ok) {
                Toast.makeText(
                    applicationContext,
                    last?.error ?: "Não deu para confirmar o envio",
                    Toast.LENGTH_LONG,
                ).show()
            }
            render(null)
        }
    }

    private fun render(override: String?) {
        val tile = qsTile ?: return
        val ui = controller.state.value
        tile.label = getString(R.string.tile_label)
        tile.state = if (ui.irAvailable) Tile.STATE_INACTIVE else Tile.STATE_UNAVAILABLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = override ?: when {
                !ui.irAvailable -> "Sem infravermelho"
                ui.lastSend?.ok == false -> "Último envio falhou"
                else -> ui.lastSent?.let { if (it.power) "Último: ${it.temperature} °C" else "Último: desligado" }
            }
        }
        tile.updateTile()
    }
}
