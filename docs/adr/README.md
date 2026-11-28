# Registros de Decisão de Arquitetura (ADRs)

Decisões de arquitetura do MeshTalk. Cada arquivo explica o contexto, a decisão, as consequências e as alternativas rejeitadas. Para registrar uma nova decisão, copie [`template.md`](template.md) com o próximo número. Veja [ADR-0001](0001-registrar-decisoes-com-adrs.md) para as regras.

Origem: `specs/001-offline-mesh-messaging/` (spec, plan, research R1–R10) e ajustes feitos na implementação.

| # | Decisão | Status |
|---|---|---|
| [0001](0001-registrar-decisoes-com-adrs.md) | Registrar decisões de arquitetura com ADRs | Aceito |
| [0002](0002-android-nativo-kotlin-jetpack-compose.md) | App Android nativo em Kotlin com Jetpack Compose, Android 8.0+ | Aceito |
| [0003](0003-operacao-totalmente-offline.md) | Operação totalmente offline, garantida pela ausência da permissão INTERNET | Aceito |
| [0004](0004-transporte-nearby-connections.md) | Transporte via Nearby Connections (P2P_CLUSTER) atrás da interface `Transport` | Aceito |
| [0005](0005-roteamento-store-and-forward-flooding.md) | Roteamento por inundação store-and-forward, 7 saltos, 24 h | Aceito |
| [0006](0006-sincronizacao-de-inventario-e-outbox.md) | Sincronização por inventário ao conectar; outbox derivada do histórico | Aceito |
| [0007](0007-confirmacao-de-entrega-com-ack-assinado.md) | Confirmação de entrega com ACK assinado, que limpa as cópias nos relays | Aceito |
| [0008](0008-identidade-sem-contas.md) | Identidade criada no aparelho, sem contas, derivada das chaves | Aceito |
| [0009](0009-criptografia-fim-a-fim-das-mensagens-privadas.md) | Criptografia fim a fim (X25519 + HKDF + AES-GCM, estilo HPKE) com Tink | Aceito |
| [0010](0010-armazenamento-das-chaves-e-perfil.md) | Chaves cifradas com Tink + Android Keystore; perfil em DataStore | Aceito |
| [0011](0011-formato-de-fio-protobuf-versionado.md) | Formato de fio em Protobuf, versionado, limite de 8 KiB | Aceito |
| [0012](0012-persistencia-room-e-limite-de-relay.md) | Persistência em Room; relay limitado a 10 MB, descartando os mais antigos | Aceito |
| [0013](0013-canal-compartilhado-aberto.md) | Um único canal compartilhado aberto, com texto assinado | Aceito |
| [0014](0014-verificacao-presencial-de-contatos.md) | Verificação presencial com código de 12 dígitos e QR; aviso de nome reutilizado | Aceito |
| [0015](0015-execucao-em-segundo-plano.md) | Serviço em primeiro plano ligado por padrão, com busca intermitente | Aceito |
| [0016](0016-arquitetura-de-modulos-e-stack.md) | Módulos `:core` (JVM) e `:app` (Android), MVVM, Hilt | Aceito |
| [0017](0017-estrategia-de-testes.md) | Testes primeiro no `:core`, malha simulada, testes de UI com Compose | Aceito |
| [0018](0018-permissoes-por-versao-do-android.md) | Permissões por versão do Android, com explicação antes do pedido | Aceito |
| [0019](0019-redesign-visual-social-dark-first.md) | Redesenho visual social "dark-first", só na camada de apresentação | Aceito |

## Decisões em aberto (candidatas a novos ADRs)

- **Sigilo futuro** (forward secrecy) para mensagens privadas — hoje não existe (ADR-0009).
- **Transporte alternativo sem Google Play Services** (BLE puro) — previsto pela interface `Transport` (ADR-0004).
- **Leitura de QR pela câmera** — T062, opcional (ADR-0014).
- **Constituição do projeto** — `.specify/memory/constitution.md` ainda está vazio; os princípios "somente offline", "testes primeiro" e "privacidade por padrão" estão registrados nos ADRs 0003, 0017 e 0009/0010.
