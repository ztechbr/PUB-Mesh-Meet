# PUB Mesh Meet

**MESH PUB - App para chats nos pubs**

App Android para conversar com as pessoas ao seu redor num pub, **sem internet**. Os celulares se conectam diretamente uns aos outros por Bluetooth e Wi-Fi e formam uma rede em malha (mesh) local: as mensagens pulam de um celular para outro até chegar a quem você quer.

> No código, o app se chama **MeshTalk** (pacote `app.meshtalk`).

## Objetivo

Pubs, bares, shows e festivais costumam ter sinal de celular ruim e Wi-Fi lotado, exatamente quando mais gente quer se comunicar. O PUB Mesh Meet existe para que as pessoas **no mesmo lugar possam se encontrar e conversar** sem depender de operadora, Wi-Fi do local ou servidor:

- **Conhecer e falar com quem está por perto**: ver quem está com o app aberto no pub e mandar uma mensagem privada.
- **Falar com o pub inteiro**: um canal público "Nearby" para avisos como "a banda começa às 22h" ou "estamos na mesa do fundo".
- **Alcançar quem está mais longe**: a mensagem é repassada pelos celulares de outras pessoas até chegar a quem está fora de alcance direto, por exemplo no outro andar.
- **Privacidade por padrão**: sem contas, sem cadastro, sem coleta de dados. As mensagens privadas são cifradas de ponta a ponta; quem repassa não consegue ler.

## Funcionalidades

| | |
|---|---|
| Sem internet | Funciona em modo avião, só com Bluetooth e Wi-Fi ligados. O app **não tem** permissão de internet e o build falha se ela aparecer. |
| Sem contas | Você escolhe um nome e começa. A identidade é criada no próprio celular. |
| Mensagens privadas | Cifradas de ponta a ponta e assinadas, com status Enviando, Entregue ou Não entregue, e botão Reenviar. |
| Rede em malha | As mensagens passam por até 7 celulares intermediários. Se a pessoa não estiver no alcance, os celulares guardam a mensagem por até 24 h e entregam quando ela aparecer. |
| Canal público "Nearby" | Uma conversa aberta para todos que estão por perto, inclusive para quem chega depois. |
| Verificação | Compare pessoalmente um código de 12 dígitos (ou QR) para ter certeza de com quem está falando. O app avisa se alguém usar o nome de uma pessoa que você verificou. |
| Segundo plano | Continua repassando mensagens com o app fechado (pode ser desligado), com busca intermitente para economizar bateria. |
| Controle dos dados | Tudo fica só no celular. Dá para apagar uma conversa ou todos os dados. |

## Como funciona

```
 Ana ──Bluetooth/Wi-Fi── Ben ──Bluetooth/Wi-Fi── Cy
  │                       │                       │
  │  mensagem cifrada  →  │  repassa (não lê)  →  │  decifra e lê
  │  ←  confirmação de entrega assinada  ←  ←  ←  │
```

- **Transporte**: Google Nearby Connections (`P2P_CLUSTER`), que usa Bluetooth, BLE e Wi-Fi sem internet.
- **Roteamento**: inundação com armazenamento e reenvio, deduplicação, limite de 7 saltos e vida de 24 h. Ao se conectarem, os celulares trocam a lista do que têm e enviam o que falta ao outro.
- **Criptografia**: identidade Ed25519 + X25519; mensagens privadas com X25519 efêmero + HKDF-SHA256 + AES-256-GCM e assinatura Ed25519; chaves protegidas pelo Android Keystore.

Os detalhes e os motivos de cada escolha estão nos [ADRs](docs/adr/README.md).

## Status

Esta é a **v1 em desenvolvimento**. A lógica da malha está coberta por testes automatizados (incluindo uma malha simulada em memória), e o app foi testado num emulador. **Ainda falta validar com celulares de verdade**, porque o Nearby Connections não funciona em emuladores. Veja os cenários em [`quickstart.md`](specs/001-offline-mesh-messaging/quickstart.md).

Limitações conhecidas:
- Precisa do **Google Play Services** instalado (não funciona sem ele).
- **Sem sigilo futuro** (forward secrecy) nas mensagens privadas.
- O canal "Nearby" é **público**: qualquer pessoa por perto lê.
- Só texto na v1 (sem fotos, áudio ou chamadas). Leitura de QR pela câmera ainda não foi feita.
- Requer Android 8.0 ou mais novo. Sem versão para iOS.

## Como compilar e testar

Requisitos: JDK 17 e Android SDK (API 35). Crie um `local.properties` com `sdk.dir=<caminho do Android SDK>` ou defina `ANDROID_HOME`.

```sh
./gradlew :core:test                        # protocolo, criptografia, roteador e malha simulada
./gradlew :app:testDebugUnitTest            # ViewModels
./gradlew :app:connectedDebugAndroidTest    # Room + UI Compose (precisa de emulador ou aparelho)
./gradlew check                             # tudo acima (exceto instrumentados) + lint + verificação "sem INTERNET"
./gradlew :app:assembleDebug                # gera app/build/outputs/apk/debug/app-debug.apk
```

Para testar a malha de verdade: instale o APK em 2–3 celulares, coloque-os em modo avião e ligue de novo Bluetooth e Wi-Fi (sem conectar a nenhuma rede).

## Estrutura

```
core/   Kotlin/JVM puro: protocolo, criptografia, roteador da malha, regra de relay, interface Transport
app/    Android: telas em Jetpack Compose, Room, DataStore, Nearby Connections, serviço em primeiro plano
docs/adr/                         Registros de decisões de arquitetura
specs/001-offline-mesh-messaging/ Especificação, plano, pesquisa, modelo de dados, contratos e tarefas
```

## Documentação

- [Especificação](specs/001-offline-mesh-messaging/spec.md) — histórias de usuário, requisitos e metas
- [Plano](specs/001-offline-mesh-messaging/plan.md) e [pesquisa](specs/001-offline-mesh-messaging/research.md)
- [Modelo de dados](specs/001-offline-mesh-messaging/data-model.md)
- [Protocolo entre aparelhos](specs/001-offline-mesh-messaging/contracts/wire-protocol.md) e [telas](specs/001-offline-mesh-messaging/contracts/ui-screens.md)
- [Tarefas](specs/001-offline-mesh-messaging/tasks.md) — 67 de 70 concluídas
- [ADRs](docs/adr/README.md) — 19 decisões de arquitetura
- [Relatório do redesenho visual](UI_REFACTOR_REPORT.md) — identidade "dark-first", com capturas antes e depois

## Licença

Distribuído sob a **Licença Apache 2.0**. Veja [`LICENSE`](LICENSE) e [`NOTICE`](NOTICE).

Copyright 2026 ztechbr. A licença não dá direito de usar o nome "PUB Mesh Meet" nem marcas associadas.
