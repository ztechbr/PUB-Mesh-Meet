# ADR-0003: Operação totalmente offline, garantida pela ausência da permissão INTERNET

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-001, FR-002, SC-006, research R2

## Contexto

O MeshTalk precisa funcionar sem internet, sem dados móveis e sem servidores, inclusive em modo avião. Também é uma promessa de privacidade: o app nunca envia nada para fora. Uma regra de "não fazer chamadas de rede" só no código pode ser quebrada sem ninguém perceber, por exemplo por uma biblioteca nova.

## Decisão

- O manifesto do app **não declara** `android.permission.INTERNET`. Qualquer `INTERNET` ou `ACCESS_NETWORK_STATE` que uma biblioteca injete é removido com `tools:node="remove"`.
- A tarefa Gradle **`verifyNoInternetPermission`** lê os manifestos mesclados (debug e release) e **falha o build** se encontrar `INTERNET`. Ela roda dentro de `./gradlew check`.
- **Nenhum SDK de analytics, crash report ou telemetria** é permitido.

## Consequências

**Positivas**
- O próprio Android bloqueia qualquer socket do app: a garantia vem do sistema, não de revisão de código.
- Uma dependência que tente adicionar internet quebra o build na hora.

**Negativas / riscos**
- Sem relatórios de crash remotos; diagnóstico depende de logs locais e testes.
- O Nearby Connections (ADR-0004) roda dentro do Google Play Services, então o app não precisa de `INTERNET`. Ainda falta confirmar isso em aparelhos reais (quickstart V13).

## Alternativas consideradas

- **Só não fazer chamadas no código** — nada impede uma regressão silenciosa.
- **Bloqueio em tempo de execução (por exemplo, `NetworkSecurityConfig`)** — mais fraco que a ausência da permissão.

## Referências

- `app/src/main/AndroidManifest.xml`
- `app/build.gradle.kts` → `verifyNoInternetPermission`
