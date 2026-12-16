# Ar Elgin

Controle infravermelho (protocolo Electra/AUX, controles YKR-*) para Elgin HJFI18C2WC.
Java puro, sem dependencias. Android 7+ com emissor IR.

- `ElectraProtocol.java`: monta os 13 bytes e os tempos do sinal.
- `MainActivity.java`: tela e envio por `ConsumerIrManager`.
- `build.sh`: compila sem Gradle no Ubuntu (pacotes listados no arquivo).

A chave `debug.keystore` (senha `android`) e so para uso pessoal.
Layout do protocolo baseado em IRremoteESP8266 (LGPL-2.1):
https://github.com/crankyoldgit/IRremoteESP8266
