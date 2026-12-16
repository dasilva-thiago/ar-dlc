# Ar DLC

App Android que controla por infravermelho o ar-condicionado **Elgin HJFI18C2WC**
(só frio, controle remoto **YKR-K/001E**), usando o emissor IR do celular.

> **App não oficial.** Não tem relação com a Elgin. Foi feito e testado em um único
> aparelho. Use por sua conta.

## O que você precisa

- Android 7 ou mais novo.
- Um celular **com emissor infravermelho** (comum em Xiaomi, Redmi e POCO). Sem ele, o app
  abre, mas avisa que não consegue enviar nada.

## Baixar

Aponte a câmera do celular para o QR code ou abra o link:

<img src="docs/qr-download.png" alt="QR code para baixar o Ar DLC" width="220">

<https://github.com/dasilva-thiago/ar-dlc/releases/latest/download/ar-dlc.apk>

O link aponta sempre para a versão mais recente.

## Instalação

1. Baixe o `ar-dlc.apk` pelo link ou QR code acima.
2. Abra o arquivo no celular. Se o Android pedir, permita "instalar apps desta fonte".
3. Se você tinha a versão antiga, chamada "Ar Elgin", pode desinstalá-la: o Ar DLC é
   instalado como um app separado.
4. Na primeira abertura, o **teste guiado** liga e desliga o ar uma vez para conferir se ele
   responde.

Atalho: puxe as Configurações rápidas, toque no lápis (editar) e arraste o bloco
**Gelar com swing** para a área ativa. Tocar no bloco envia o comando sem abrir o app.

## O que funciona

| Função | Situação |
|---|---|
| Ligar, Desligar | testado no ar |
| Gelar com swing (frio + swing vertical em um só comando) | testado no ar |
| Temperatura de 16 a 30 °C | testado no ar |
| Vento automático | testado no ar |
| Swing vertical | testado no ar |
| Modos Automático, Seco, Ventilar | experimental |
| Modo Quente (só aparece se marcar "Meu ar é quente e frio") | experimental |
| Vento baixo, médio, alto | experimental |
| Swing horizontal | experimental |
| Turbo e Silencioso (um desliga o outro) | experimental |
| Limpeza | experimental |
| Luz do painel | experimental |

"Experimental" quer dizer que o comando segue o protocolo documentado, mas ainda não foi
confirmado neste ar.

## Limites

- **A tela mostra o último comando enviado, não o estado real do ar.** O ar não responde ao
  celular. Se alguém usar o controle original, a tela pode ficar diferente.
- Com o ar desligado, mudar temperatura, modo ou vento **só salva** o ajuste. Ele é enviado
  quando você toca em **Ligar** ou **Gelar com swing**.
- Se o envio falhar, o app avisa e a tela continua no último comando que deu certo.
- Alcance de alguns metros, com o topo do celular apontado para o painel do ar.
- Não tem timer, sleep nem conforto (I Feel). Veja abaixo o que falta para incluir.
- Outros modelos que usam o protocolo Electra/AUX podem responder, mas não foram testados.

### O que faltaria capturar do controle original

Para incluir funções sem chutar bytes, é preciso gravar os quadros que o controle
YKR-K/001E envia. Um jeito é um receptor IR (por exemplo TSOP38238) num ESP8266 com o
exemplo `IRrecvDumpV2` da IRremoteESP8266. Para cada item, anote os 13 bytes e o que a
tela do controle mostrava:

- **Timer para ligar e para desligar**: alguns valores (0,5 h, 1 h, 2 h, 10 h, 24 h) e o
  cancelamento. Os bytes 3, 7, 8 e 10 hoje vão zerados e são os candidatos.
- **Sleep**: ligar e desligar em cada modo, e os níveis, se o controle tiver.
- **Conforto (I Feel)**: o quadro ao ativar, os quadros que o controle repete sozinho com a
  temperatura ambiente e o quadro ao desativar. A IRremoteESP8266 descreve bits para isso
  (byte 3 bit 6, byte 6 bit 3, byte 7), mas eles não foram confirmados neste controle, e o
  celular não mede a temperatura do ambiente.
- **Luz do painel**: confirmar se este controle usa 0x15 ou 0x19 no byte 11.
- Qualquer outro botão do controle (eco, saúde, °C/°F), se existir.

## Área de testes

Fica fechada no fim da tela. Mostra os bytes do último envio, deixa enviar um comando em hex
(o checksum é recalculado) e tem variantes de "Gelar com swing" para diagnóstico:

- **A** (padrão, usada nos botões): frio + swing vertical, byte 11 = 0x08.
- **B**: swing vertical e horizontal.
- **C**: byte 11 = 0x05.
- **D**: liga sem swing e, 1,2 s depois, envia com swing.

## Para quem vai compilar

Requisitos: JDK 17 ou mais novo e Android SDK (platform 35, build-tools 35). Crie
`local.properties` com `sdk.dir=...` ou defina `ANDROID_HOME`.

```sh
./gradlew test               # testes do protocolo e do controle
./gradlew lintDebug          # lint
./gradlew assembleRelease    # APK em app/build/outputs/apk/release/
```

Estrutura:

- `protocol/`: protocolo puro em Kotlin, sem Android. Monta os 13 bytes, o checksum e os
  tempos do sinal. `SignalLockTest` trava os bytes e tempos que já funcionam no ar e compara
  tudo com uma cópia congelada do código Java original
  (`protocol/src/test/java/.../LegacyElectraProtocol.java`).
- `app/.../control/AcController.kt`: regras (fila de envio, ar desligado, falhas), sem
  Android, com testes em `app/src/test`.
- `app/.../ui/`: telas em Jetpack Compose. `tile/`: bloco das Configurações rápidas.

### Assinatura de release

A chave **nunca** vai para o Git (`.gitignore` bloqueia `*.jks`, `*.keystore` e
`keystore.properties`). Crie `keystore.properties` na raiz:

```properties
storeFile=C:/caminho/fora/do/projeto/release.jks
storePassword=...
keyAlias=release
keyPassword=...
```

Sem esse arquivo, o build de release sai sem assinatura. Guarde a chave e a senha em
backup: sem elas, não dá para publicar atualizações que instalem por cima.

## Créditos e licenças

O mapa de bits e os tempos do protocolo Electra/AUX seguem a documentação da biblioteca
**IRremoteESP8266** (`src/ir_Electra.h` e `ir_Electra.cpp`), de David Conran e
colaboradores, licenciada sob **LGPL-2.1**:
<https://github.com/crankyoldgit/IRremoteESP8266>

**Obrigações da LGPL-2.1 (verificação):** este app **não inclui, não liga e não distribui
código da IRremoteESP8266**. O protocolo foi escrito do zero em Kotlin a partir das posições
de bits e dos tempos documentados, que são dados técnicos. Por isso o app não é uma "obra
baseada na Biblioteca" no sentido da LGPL-2.1, e as obrigações dela (entregar o código-fonte
da biblioteca, permitir religar, anexar o texto da licença) não se aplicam. O crédito acima
é mantido por reconhecimento. **Se algum dia código da biblioteca for copiado ou traduzido
para cá**, aquela parte passa a seguir a LGPL-2.1: manter os avisos de copyright, incluir o
texto da licença, marcar as alterações e oferecer o código-fonte correspondente. Isto é uma
leitura técnica, não um parecer jurídico.

O app usa Kotlin, kotlinx.coroutines e bibliotecas AndroidX/Jetpack Compose, todas sob
Apache 2.0 (<https://www.apache.org/licenses/LICENSE-2.0>).

A licença deste próprio app ainda não foi escolhida.
