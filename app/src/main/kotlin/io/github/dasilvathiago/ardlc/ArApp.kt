package io.github.dasilvathiago.ardlc

import android.app.Application
import io.github.dasilvathiago.ardlc.control.AcController
import io.github.dasilvathiago.ardlc.platform.ConsumerIrTransmitter
import io.github.dasilvathiago.ardlc.platform.PrefsStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/** Um único controlador para a tela e o bloco de Configurações rápidas, com uma só fila de envio. */
class ArApp : Application() {
    val controller: AcController by lazy {
        AcController(
            transmitter = ConsumerIrTransmitter(this),
            store = PrefsStateStore(this),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            irDispatcher = Executors.newSingleThreadExecutor { r -> Thread(r, "ir-transmit") }
                .asCoroutineDispatcher(),
        )
    }
}
