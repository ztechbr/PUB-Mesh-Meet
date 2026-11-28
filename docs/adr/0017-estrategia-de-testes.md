# ADR-0017: Testes primeiro no `:core`, malha simulada em memória e testes de UI com Compose

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: research R10, quickstart.md, ADR-0004, ADR-0016

## Contexto

O Nearby Connections não roda em emuladores nem em CI. Os cenários mais importantes (vários saltos, partição e reencontro, limite de saltos, limite de armazenamento) são difíceis ou impossíveis de montar à mão com celulares.

## Decisão

- **`:core`, testes primeiro** (JUnit 5 + kotlinx-coroutines-test): codec, criptografia e roteador têm testes escritos antes do código.
- **`SimulatedTransport` / `TestMesh`**: liga vários nós em memória em qualquer topologia (linha, estrela, anel, partição e reencontro), com relógio falso. Cenários das Stories 2 e 3 rodam como testes unitários rápidos e determinísticos.
- **`:app`**: testes de ViewModel com fakes e Turbine (JUnit 4); testes instrumentados de Room (`DaoTest`) e de Compose UI (`Us1UiTest`) num emulador.
- **`verifyNoInternetPermission`** faz parte de `./gradlew check` (ADR-0003).
- **Configuração só de debug**: o `DebugSettings` em `src/debug` permite encurtar a vida das mensagens para testar expiração (quickstart V7); em `src/release` sempre vale 24 h.
- **Testes manuais em aparelhos**: cenários V1–V15 do `quickstart.md`, com 2–3 celulares em modo avião, incluindo medição de bateria.

## Consequências

**Positivas**
- Quase toda a lógica de malha é testada sem rádio.
- Regressões no protocolo aparecem em segundos.

**Negativas / riscos**
- A integração real com o Nearby só é validada em aparelhos físicos (T070 pendente).
- O simulador entrega tudo de forma instantânea e confiável; perdas e atrasos reais de rádio não são simulados.

## Alternativas consideradas

- **Só testes manuais em aparelhos** — lentos, não cobrem limite de saltos nem de armazenamento.
- **Robolectric para o roteador** — desnecessário com o `:core` em JVM puro.

## Referências

- `core/src/test/kotlin/app/meshtalk/core/sim/`
- `app/src/test/`, `app/src/androidTest/`
- `app/src/debug/kotlin/app/meshtalk/debug/DebugSettings.kt`
- `specs/001-offline-mesh-messaging/quickstart.md`
