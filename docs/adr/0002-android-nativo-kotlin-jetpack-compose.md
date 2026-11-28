# ADR-0002: App Android nativo em Kotlin com Jetpack Compose, Android 8.0+

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: spec (Esclarecimentos, Q1), research R9, ADR-0016

## Contexto

O pedido do produto é um app Android, feito com Jetpack Compose, que funcione sem internet. O app depende muito de APIs de rádio do aparelho (Bluetooth, Wi-Fi direto, serviço em primeiro plano), que mudam bastante entre versões do Android. Celulares mais antigos e baratos são importantes em quedas de rede e emergências.

## Decisão

- App **nativo Android**, em **Kotlin 2.x**, interface em **Jetpack Compose + Material 3**, uma única Activity com **Navigation Compose**.
- **minSdk 26 (Android 8.0)**, targetSdk/compileSdk 35.
- Só Android na v1. iOS e compatibilidade com outros apps de malha estão fora do escopo.

## Consequências

**Positivas**
- Cobre quase todos os celulares Android em uso.
- Acesso direto às APIs de rádio e de serviço em segundo plano.
- Compose permite UI declarativa e testável (`createComposeRule`).

**Negativas / riscos**
- Android 8–11 tem regras de permissão diferentes (localização para Bluetooth), o que exige lógica por versão (ADR-0018).
- APIs X25519 da plataforma só existem a partir do API 33, o que levou à biblioteca Tink (ADR-0009).
- Sem iOS na v1.

## Alternativas consideradas

- **Android 10+ / 12+** — modelo de permissões mais simples, mas exclui aparelhos mais antigos.
- **Android 6+** — alcance maior, mas suporte de rádio menos confiável e custo de teste alto.
- **Multiplataforma (Flutter, React Native, KMP com UI compartilhada)** — o pedido foi Jetpack Compose, e as APIs de rádio exigiriam código nativo de qualquer jeito.

## Referências

- `app/build.gradle.kts` (minSdk, targetSdk)
- `specs/001-offline-mesh-messaging/spec.md` → Esclarecimentos
