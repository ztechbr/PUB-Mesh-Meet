# ADR-0011: Formato de fio em Protobuf (kotlinx-serialization), com versão e limite de 8 KiB

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: research R5, contracts/wire-protocol.md

## Contexto

Todos os aparelhos precisam falar exatamente o mesmo protocolo, e ele vai evoluir. Os bytes passam por Bluetooth, então o tamanho importa. O código de protocolo fica no módulo `:core`, que é JVM puro.

## Decisão

- Todos os pacotes usam **kotlinx-serialization-protobuf** com `@ProtoNumber` fixos.
- Envelope externo `Frame { version, type, header, body }`, com `version = 1`. Frames de versão desconhecida são descartados; campos desconhecidos são ignorados.
- Tipos: ANNOUNCE, DIRECT, CHANNEL, ACK (roteados) e INVENTORY, REQUEST (só na ligação).
- **Tamanho máximo de frame: 8.192 bytes.** Texto de até 1.000 caracteres cabe com folga, então não há fragmentação.
- Assinaturas e AAD cobrem o cabeçalho com `hopsRemaining = 0`, o único campo que muda no caminho.
- Campos novos devem ser opcionais; mudanças incompatíveis aumentam `version`.

## Consequências

**Positivas**
- Binário compacto, sem etapa de geração de código, roda no `:core`.
- Evolução compatível pela numeração de campos.

**Negativas / riscos**
- Sem um arquivo `.proto` oficial; o contrato é `wire-protocol.md` junto com as classes Kotlin.
- Mensagens maiores que 8 KiB (mídia) exigiriam fragmentação no futuro.

## Alternativas consideradas

- **JSON** — 2–3× maior.
- **Protobuf com protoc** — etapa extra de build sem ganho nesta escala.
- **CBOR** — serviria, mas a numeração do protobuf facilita raciocinar sobre compatibilidade.

## Referências

- `core/src/main/kotlin/app/meshtalk/core/protocol/Frames.kt`, `FrameCodec.kt`
- `specs/001-offline-mesh-messaging/contracts/wire-protocol.md`
- Teste: `FrameCodecTest.kt`
