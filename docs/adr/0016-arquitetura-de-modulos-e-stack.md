# ADR-0016: Dois módulos (`:core` JVM puro e `:app` Android), MVVM, Hilt e catálogo de versões

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: plan.md (Estrutura), research R9, R10, ADR-0017

## Contexto

A lógica que decide **o que** é enviado e **se** algo é confiável (protocolo, criptografia, roteamento) é a parte mais crítica e precisa ser testada sem rádios, emuladores ou Android. A UI e a integração com o Android mudam por outros motivos.

## Decisão

- **`:core`** (Kotlin/JVM puro, sem dependências Android): modelos, protocolo, criptografia, roteador, regra de relay e a interface `Transport`.
- **`:app`** (Android): Compose UI, Room, DataStore, Nearby Connections, serviço, permissões. Depende de `:core`.
- A interface **`Transport`** é a fronteira que permite testar a malha sem rádio. O roteador recebe `PeerDirectory`, `SeenStore`, `RelayStore`, `MessageSink`, `Outbox` e `Clock` como interfaces; o app fornece as versões com Room.
- UI em **MVVM**: `ViewModel` + `StateFlow`, Composables sem estado nas partes testadas (`NameContent`, `NearbyContent`, `ChatComposer`).
- **Hilt** para injeção de dependência (KSP para Hilt e Room).
- **Coroutines/Flow** em todo o código.
- Versões num **catálogo Gradle** (`gradle/libs.versions.toml`): AGP 8.7.3, Kotlin 2.0.21, Gradle 8.10.2, JDK 17.

## Consequências

**Positivas**
- Testes do `:core` rodam em segundos no JVM e simulam malhas inteiras.
- Fronteiras claras entre regra de negócio e plataforma.

**Negativas / riscos**
- Mais interfaces e adaptadores do que um módulo único.
- O Tink precisa ser `compileOnly` no `:core` para não conflitar com `tink-android`.

## Alternativas consideradas

- **Módulo único** — mais simples, mas testar roteamento exigiria Android/Robolectric.
- **Kotlin Multiplatform** — útil se houver iOS no futuro; desnecessário na v1 (só Android).
- **Koin em vez de Hilt** — serviria; Hilt é o padrão do Android e valida o grafo na compilação.

## Referências

- `settings.gradle.kts`, `core/build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`
- `app/src/main/kotlin/app/meshtalk/di/AppModule.kt`
