package io.github.dasilvathiago.ardlc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.dasilvathiago.ardlc.control.AcController

private enum class Step { INTRO, WAIT_COOL, ASK_COOL, OFF, WAIT_OFF, ASK_OFF, SEND_FAILED, HELP, DONE }

/** Primeiro uso: liga e desliga o ar uma vez e pergunta se ele respondeu. */
@Composable
fun GuidedTest(
    ui: AcController.UiState,
    c: AcController,
    padding: PaddingValues,
    onFinish: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(Step.INTRO) }
    var waitingFrom by rememberSaveable { mutableLongStateOf(-1L) }

    BackHandler(onBack = onFinish)

    // Espera o resultado do envio que este passo pediu.
    LaunchedEffect(ui.lastSend?.seq, ui.sending, step) {
        val last = ui.lastSend
        if ((step == Step.WAIT_COOL || step == Step.WAIT_OFF) && !ui.sending &&
            last != null && last.seq > waitingFrom
        ) {
            step = when {
                !last.ok -> Step.SEND_FAILED
                step == Step.WAIT_COOL -> Step.ASK_COOL
                else -> Step.ASK_OFF
            }
        }
    }

    fun send(next: Step, action: () -> Unit) {
        waitingFrom = ui.lastSend?.seq ?: 0L
        step = next
        action()
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Teste guiado",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )

        if (!ui.irAvailable) {
            Body(
                "Este celular não tem emissor infravermelho, então não consegue controlar o ar. " +
                    "Você pode abrir o app e ver a tela, mas nenhum comando será enviado.",
            )
            Primary("Entendi", onClick = onFinish)
            return@Column
        }

        when (step) {
            Step.INTRO -> {
                StepLabel("Passo 1 de 2")
                Body(
                    "Vamos ver se o seu ar responde. Fique a até 5 metros, aponte o topo do celular " +
                        "para o painel do ar e toque no botão abaixo. Ele envia: frio, ${ui.desired.temperature} °C, " +
                        "vento auto e swing.",
                )
                Primary("Gelar com swing", AppIcons.Snowflake) { send(Step.WAIT_COOL, c::coolWithSwing) }
            }
            Step.WAIT_COOL, Step.WAIT_OFF -> Body("Enviando…", live = true)
            Step.ASK_COOL -> {
                Body("O ar bipou e começou a funcionar?", live = true)
                Primary("Sim") { step = Step.OFF }
                Secondary("Não") { step = Step.HELP }
            }
            Step.OFF -> {
                StepLabel("Passo 2 de 2")
                Body("Agora vamos desligar. Continue apontando para o ar.")
                Primary("Desligar") { send(Step.WAIT_OFF, c::turnOff) }
            }
            Step.ASK_OFF -> {
                Body("O ar desligou?", live = true)
                Primary("Sim") { step = Step.DONE }
                Secondary("Não") { step = Step.HELP }
            }
            Step.SEND_FAILED -> {
                Body(ui.lastSend?.error ?: "O envio falhou.", live = true)
                Primary("Tentar de novo") { step = Step.INTRO }
            }
            Step.HELP -> {
                Body(
                    "Algumas coisas para tentar:\n" +
                        "• Chegue mais perto e aponte direto para o painel do ar.\n" +
                        "• Tire a capinha se ela cobrir o emissor (no topo do celular).\n" +
                        "• Confira se o ar está na tomada e se o controle original funciona.\n" +
                        "• Na Área de testes, experimente as variantes B, C e D.\n\n" +
                        "Este app foi testado só no Elgin HJFI18C2WC. Outros modelos podem não responder.",
                )
                Primary("Tentar de novo") { step = Step.INTRO }
            }
            Step.DONE -> {
                Body("Tudo certo! O app funciona com o seu ar.", live = true)
                Primary("Começar", onClick = onFinish)
            }
        }

        Spacer(Modifier.heightIn(min = 8.dp))
        if (step != Step.DONE) {
            TextButton(onClick = onFinish, modifier = Modifier.heightIn(min = 48.dp)) { Text("Pular teste") }
        }
    }
}

@Composable
private fun StepLabel(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Body(text: String, live: Boolean = false) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    modifier = if (live) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
)

@Composable
private fun Primary(label: String, icon: ImageVector? = null, onClick: () -> Unit) = Button(
    onClick = onClick,
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp),
) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
    }
    Text(label, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Secondary(label: String, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp),
) { Text(label, style = MaterialTheme.typography.titleMedium) }
