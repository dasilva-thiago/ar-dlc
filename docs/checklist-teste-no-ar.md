# Checklist de teste no ar

Antes: desinstale a versão antiga, instale o APK novo e aponte o topo do celular para o ar,
a 2 ou 3 metros. Em cada item, confira o bipe e o que o painel do ar mostra. Se algo falhar,
abra a **Área de testes** e anote os bytes de **Último envio**.

## 1. Sinal já confirmado (não pode ter mudado)

- [ ] Teste guiado na primeira abertura: "Gelar com swing" liga o ar e "Desligar" desliga.
- [ ] Ar desligado, 18 °C: **Gelar com swing** liga em frio, 18 °C, vento auto, aleta
      mexendo. Área de testes mostra `C3 50 E0 00 A0 00 20 00 00 20 00 08 DB`.
- [ ] **Desligar** desliga. Mostra `C3 50 E0 00 A0 00 20 00 00 00 00 08 BB`.
- [ ] Ligado: **+** e **−** mudam a temperatura no painel, de 16 a 30 °C.
- [ ] Swing vertical (Mais funções): desligar para a aleta; ligar faz mexer de novo.

## 2. Comportamento do app

- [ ] Ar desligado: mude a temperatura e o vento. O ar **não** bipa. Toque em **Ligar**: o ar
      liga já com os ajustes novos.
- [ ] Toque **+** cinco vezes rápido: o painel termina na temperatura final, sem travar.
- [ ] Cubra o emissor e toque em **+**: o ar não muda, mas o app mostra o envio como feito.
      É esperado: o app só detecta falha quando o Android recusa o envio, não quando o ar
      deixa de receber.
- [ ] Gire a tela e feche e reabra o app: os ajustes e o "Último comando enviado" continuam.
- [ ] Bloco **Gelar com swing** nas Configurações rápidas liga o ar sem abrir o app e mostra
      "Último: 18 °C" (Android 10+).
- [ ] Tema escuro do sistema: a tela fica escura e legível.
- [ ] TalkBack ligado: botões **+**/**−** são lidos como "Aumentar/Diminuir temperatura",
      a temperatura é anunciada ao mudar e os modos são lidos como "selecionado".

## 3. Funções experimentais (anote o resultado de cada uma)

Ligue o ar antes. Se uma função funcionar, ela pode deixar de ser "experimental".

| Função | Como testar | Esperado no ar | OK? |
|---|---|---|---|
| Modo Automático | Modo → Automático | painel mostra auto | |
| Modo Seco | Modo → Seco | ícone de gota / desumidificar | |
| Modo Ventilar | Modo → Ventilar | só ventila; **+**/**−** ficam desabilitados no app | |
| Modo Quente | marcar "Meu ar é quente e frio", Modo → Quente | modelo só frio deve ignorar ou bipar sem aquecer | |
| Vento baixo | Mais funções → Baixa | ventilação mais fraca | |
| Vento médio | Mais funções → Média | ventilação média | |
| Vento alto | Mais funções → Alta | ventilação forte | |
| Swing horizontal | ligar a chave | aletas laterais mexem (se o modelo tiver) | |
| Turbo | ligar a chave | turbo no painel; silencioso desliga no app | |
| Silencioso | ligar a chave | modo silencioso; turbo desliga no app | |
| Limpeza | ligar a chave | indicador de limpeza / autolimpeza | |
| Luz do painel | tocar o botão duas vezes | visor apaga e acende; byte 11 = `15` só nesses envios | |

Bytes esperados para conferir na Área de testes (ligado, frio, 18 °C, vento auto, swing
vertical, mudando só a função da linha):

| Função | Bytes |
|---|---|
| Automático | `C3 50 E0 00 A0 00 00 00 00 20 00 08 BB` |
| Seco | `C3 50 E0 00 A0 00 40 00 00 20 00 08 FB` |
| Ventilar | `C3 50 E0 00 A0 00 C0 00 00 20 00 08 7B` |
| Quente | `C3 50 E0 00 A0 00 80 00 00 20 00 08 3B` |
| Vento baixo | `C3 50 E0 00 60 00 20 00 00 20 00 08 9B` |
| Vento médio | `C3 50 E0 00 40 00 20 00 00 20 00 08 7B` |
| Vento alto | `C3 50 E0 00 20 00 20 00 00 20 00 08 5B` |
| Swing horizontal | `C3 50 00 00 A0 00 20 00 00 20 00 08 FB` |
| Turbo | `C3 50 E0 00 A0 40 20 00 00 20 00 08 1B` |
| Silencioso | `C3 50 E0 00 A0 80 20 00 00 20 00 08 5B` |
| Limpeza | `C3 50 E0 00 A0 00 20 00 00 24 00 08 DF` |
| Luz do painel | `C3 50 E0 00 A0 00 20 00 00 20 00 15 E8` |

## 4. Se algo não responder

- Repita mais perto e sem capinha.
- Na Área de testes, tente as variantes B, C e D e anote qual funcionou.
- Se tiver como gravar o controle original, compare os bytes do mesmo botão.
