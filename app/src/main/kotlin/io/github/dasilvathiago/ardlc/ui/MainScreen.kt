package io.github.dasilvathiago.ardlc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dasilvathiago.ardlc.control.AcController
import io.github.dasilvathiago.ardlc.control.AcController.TestVariant
import io.github.dasilvathiago.ardlc.protocol.ElectraAc
import io.github.dasilvathiago.ardlc.protocol.FanSpeed
import io.github.dasilvathiago.ardlc.protocol.Mode

@Composable
fun MainScreen(
    ui: AcController.UiState,
    c: AcController,
    padding: PaddingValues,
    onOpenGuide: () -> Unit,
) {
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var testsOpen by rememberSaveable { mutableStateOf(false) }
    val canSend = ui.irAvailable

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (!ui.irAvailable) NoIrBanner()

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ClimatePanel(ui, c)
            Button(
                onClick = c::coolWithSwing,
                enabled = canSend,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp),
            ) {
                Icon(AppIcons.Snowflake, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text("Gelar com swing", style = MaterialTheme.typography.titleLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(
                    onClick = c::turnOn,
                    enabled = canSend,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp),
                ) { Text("Ligar", style = MaterialTheme.typography.titleMedium) }
                OutlinedButton(
                    onClick = c::turnOff,
                    enabled = canSend,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(
                        1.dp,
                        if (canSend) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp),
                ) { Text("Desligar", style = MaterialTheme.typography.titleMedium) }
            }
        }

        ModeSelector(ui, c)

        ExpandableSection("Mais funções", moreOpen, { moreOpen = !moreOpen }) {
            MoreFunctions(ui, c, onOpenGuide)
        }
        ExpandableSection("Área de testes", testsOpen, { testsOpen = !testsOpen }) {
            TestArea(ui, c)
        }

        Text(
            "O painel mostra o último comando enviado, não o estado real do ar. O ar não responde " +
                "ao celular: se alguém usar o controle original, a tela pode ficar diferente.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoIrBanner() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .semantics(mergeDescendants = true) { },
        ) {
            Text(
                "Este celular não tem infravermelho",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "O app precisa de um emissor infravermelho (comum em Xiaomi, Redmi e POCO) para " +
                    "controlar o ar. Você pode ver a tela, mas nada será enviado.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * Painel principal: último comando enviado, temperatura e os botões − e +.
 * A cor acompanha o pedido atual: neutro desligado, azul no frio, âmbar no quente.
 */
@Composable
private fun ClimatePanel(ui: AcController.UiState, c: AcController) {
    val s = ui.desired
    val scheme = MaterialTheme.colorScheme
    val fanMode = s.mode == Mode.FAN
    val failed = ui.lastSend?.ok == false && !ui.sending
    val targetBg = when {
        !s.power -> scheme.surfaceContainerHigh
        s.mode == Mode.HEAT -> scheme.tertiaryContainer
        s.mode == Mode.FAN || s.mode == Mode.DRY -> scheme.secondaryContainer
        else -> scheme.primaryContainer
    }
    val targetFg = when {
        !s.power -> scheme.onSurface
        s.mode == Mode.HEAT -> scheme.onTertiaryContainer
        s.mode == Mode.FAN || s.mode == Mode.DRY -> scheme.onSecondaryContainer
        else -> scheme.onPrimaryContainer
    }
    val bg by animateColorAsState(targetBg, label = "painel")
    val fg by animateColorAsState(targetFg, label = "textoPainel")
    val caption = when {
        !s.power -> "Desligado. O ajuste fica salvo e vai junto quando você ligar."
        fanMode -> "Ventilar · vento ${s.fan.label().lowercase()} · sem temperatura"
        else -> "${s.mode.label()} · vento ${s.fan.label().lowercase()}"
    }

    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) {
                Text("Último comando enviado", style = MaterialTheme.typography.labelLarge, color = fg.copy(alpha = 0.78f))
                Text(
                    ui.lastSent?.summary() ?: "Nenhum ainda",
                    style = MaterialTheme.typography.titleMedium,
                )
                when {
                    ui.sending -> Text("Enviando…", style = MaterialTheme.typography.bodyMedium)
                    failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = scheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "O último envio falhou. Nada mudou.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                        )
                    }
                }
            }

            Text(
                buildAnnotatedString {
                    append(s.temperature.toString())
                    withStyle(SpanStyle(fontSize = 40.sp, fontWeight = FontWeight.Normal)) { append("°C") }
                },
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 88.sp,
                    lineHeight = 96.sp,
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = "tnum",
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .alpha(if (fanMode || !s.power) 0.55f else 1f)
                    .semantics {
                        contentDescription = if (fanMode) "Temperatura não se aplica no modo Ventilar"
                        else "Temperatura ${s.temperature} graus"
                        liveRegion = LiveRegionMode.Polite
                    },
            )
            Text(
                caption,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = fg.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )

            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepButton(AppIcons.Minus, "Diminuir temperatura", !fanMode && s.temperature > ElectraAc.MIN_TEMP) {
                    c.changeTemperature(-1)
                }
                StepButton(Icons.Filled.Add, "Aumentar temperatura", !fanMode && s.temperature < ElectraAc.MAX_TEMP) {
                    c.changeTemperature(1)
                }
            }
            if (ui.sending) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = fg, trackColor = fg.copy(alpha = 0.16f))
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun RowScope.StepButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 64.dp)
            .semantics { contentDescription = description },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun ModeSelector(ui: AcController.UiState, c: AcController) {
    val s = ui.desired
    val modes = buildList {
        add(Mode.COOL); add(Mode.AUTO); add(Mode.DRY); add(Mode.FAN)
        if (ui.settings.heatEnabled || s.mode == Mode.HEAT) add(Mode.HEAT)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Modo")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { m ->
                        OptionButton(
                            label = m.label(),
                            tag = if (m.isExperimental()) EXPERIMENTAL else null,
                            selected = s.mode == m,
                            onClick = { c.setMode(m) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun MoreFunctions(ui: AcController.UiState, c: AcController, onOpenGuide: () -> Unit) {
    val s = ui.desired
    SectionTitle("Velocidade do vento")
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FanSpeed.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f ->
                    OptionButton(
                        label = f.label(),
                        tag = if (f.isExperimental()) EXPERIMENTAL else null,
                        selected = s.fan == f,
                        onClick = { c.setFan(f) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    ToggleRow("Swing vertical", null, s.swingVertical, c::setSwingVertical)
    ToggleRow("Swing horizontal", EXPERIMENTAL, s.swingHorizontal, c::setSwingHorizontal)
    ToggleRow("Turbo", "$EXPERIMENTAL · desliga o silencioso", s.turbo, c::setTurbo)
    ToggleRow("Silencioso", "$EXPERIMENTAL · desliga o turbo", s.quiet, c::setQuiet)
    ToggleRow("Limpeza", EXPERIMENTAL, s.clean, c::setClean)

    OutlinedButton(
        onClick = { c.toggleLight() },
        enabled = s.power && ui.irAvailable,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) { Text("Luz do painel ($EXPERIMENTAL)") }
    Text(
        if (s.power) "Acende ou apaga o visor do ar. Cada toque envia o comando uma vez."
        else "Disponível com o ar ligado.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    HorizontalDivider()
    ToggleRow(
        "Meu ar é quente e frio",
        "Mostra o modo Quente ($EXPERIMENTAL). O modelo testado é só frio.",
        ui.settings.heatEnabled,
        c::setHeatEnabled,
        checkbox = true,
    )
    TextButton(onClick = onOpenGuide, modifier = Modifier.heightIn(min = 48.dp)) {
        Text("Refazer o teste guiado")
    }

    HorizontalDivider()
    SectionTitle("Sobre")
    Text(
        "App não oficial, sem relação com a Elgin. Testado no Elgin HJFI18C2WC (só frio, " +
            "controle YKR-K/001E). Funções marcadas como experimentais ainda não foram testadas no ar.\n\n" +
            "Mapa de bits do protocolo baseado na documentação da biblioteca IRremoteESP8266 " +
            "(LGPL-2.1), github.com/crankyoldgit/IRremoteESP8266. Usa bibliotecas AndroidX e " +
            "Kotlin (Apache 2.0).",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TestArea(ui: AcController.UiState, c: AcController) {
    var hex by rememberSaveable { mutableStateOf("") }
    var hexError by rememberSaveable { mutableStateOf<String?>(null) }
    val last = ui.lastSend

    Text(
        "Para diagnóstico. Os botões principais usam a variante A.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SectionTitle("Último envio")
    SelectionContainer {
        Text(
            last?.hex?.joinToString("\n") ?: "Nada enviado ainda",
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (last?.error != null) {
        Text(last.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }

    SectionTitle("Gelar com swing em outras variantes")
    VariantButton("B: swing nos dois eixos", ui.irAvailable) { c.sendVariant(TestVariant.B_BOTH_SWINGS) }
    VariantButton("C: outro código no byte 11 (05)", ui.irAvailable) { c.sendVariant(TestVariant.C_ALT_KEY) }
    VariantButton("D: liga sem swing e, 1,2 s depois, com swing", ui.irAvailable) {
        c.sendVariant(TestVariant.D_ON_THEN_SWING)
    }

    SectionTitle("Enviar em hex")
    OutlinedTextField(
        value = hex,
        onValueChange = { hex = it; hexError = null },
        label = { Text("Comando (12 ou 13 bytes)") },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        isError = hexError != null,
        supportingText = {
            Text(hexError ?: "O checksum é recalculado. Não muda o estado mostrado.")
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { hex = last?.hex?.last().orEmpty(); hexError = null },
            enabled = last != null,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp),
        ) { Text("Usar último") }
        Button(
            onClick = { hexError = c.sendRawHex(hex) },
            enabled = ui.irAvailable,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp),
        ) { Text("Enviar hex") }
    }
}

@Composable
private fun VariantButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) { Text(label, textAlign = TextAlign.Center) }
}
