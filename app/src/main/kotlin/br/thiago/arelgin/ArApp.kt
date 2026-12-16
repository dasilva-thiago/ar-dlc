package br.thiago.arelgin

import android.app.Application
import br.thiago.arelgin.control.AcController
import br.thiago.arelgin.platform.ConsumerIrTransmitter
import br.thiago.arelgin.platform.PrefsStateStore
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
