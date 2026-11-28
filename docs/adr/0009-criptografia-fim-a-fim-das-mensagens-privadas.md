# ADR-0009: Criptografia fim a fim das mensagens privadas (X25519 + HKDF + AES-256-GCM, estilo HPKE) com primitivas do Tink

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-010, SC-007, research R4, ADR-0008

## Contexto

As mensagens privadas atravessam aparelhos de estranhos (os relays). Elas precisam ser ilegíveis e impossíveis de falsificar para todos, menos remetente e destinatário. O Android 8.0 não tem X25519 na plataforma (só a partir do API 33). A API de HPKE do Tink trabalha com *keysets* e não aceita facilmente as chaves públicas brutas recebidas por ANNOUNCE.

## Decisão

- **Sigilo**: para cada mensagem, uma chave **X25519 efêmera** nova; segredo compartilhado → **HKDF-SHA256** (salt = pública efêmera ‖ pública do destinatário, info = `"MeshTalk v1 direct"`) → **AES-256-GCM** com nonce aleatório de 12 bytes. O **cabeçalho do pacote (sem saltos) entra como dado associado (AAD)**, então trocar o cabeçalho invalida a mensagem.
- **Autenticidade**: dentro do conteúdo cifrado vai uma assinatura **Ed25519** do remetente sobre `messageId ‖ destinatário ‖ createdAt ‖ texto`.
- Implementado com as primitivas `X25519`, `Hkdf`, `Ed25519Sign/Verify` do **Google Tink** e AES-GCM da JCA. É **equivalente em estrutura ao HPKE no modo base**, mas **não é compatível byte a byte com a RFC 9180**.
- No módulo `:core`, o Tink é `compileOnly` (o app fornece `tink-android`; os testes usam `tink`).

## Consequências

**Positivas**
- Relays só veem bytes cifrados; nenhum texto privado fica legível neles (verificado em `MultiHopTest`).
- Funciona com chaves brutas e em todas as versões a partir do API 26.

**Negativas / riscos**
- **Sem sigilo futuro (forward secrecy)**: se a chave de longo prazo de alguém for roubada, mensagens capturadas antes podem ser decifradas.
- O `peerId` do destinatário vai **em claro** no cabeçalho, porque os relays precisam dele para rotear e limpar cópias. É uma exposição de metadados aceita na v1.
- Construção própria em vez da API pronta de HPKE: precisa de cuidado e revisão.

## Alternativas consideradas

- **HPKE do Tink via keysets** — difícil de usar com chaves brutas.
- **libsodium (Lazysodium)** — bibliotecas nativas, ~1 MB a mais por ABI.
- **Signal Protocol (double ratchet)** — tem sigilo futuro, mas precisa de sessões bidirecionais confiáveis, que uma malha store-and-forward não garante. Adiado.
- **ECDH P-256 da plataforma** — funciona no API 26, mas é mais fácil de usar errado.

## Referências

- `core/src/main/kotlin/app/meshtalk/core/crypto/SealedBox.kt`
- `MeshRouter.buildDirectFrame`, `MeshRouter.onDirect`
- Testes: `CryptoTest.kt`, `DirectMessagingTest.kt`, `MultiHopTest.kt`
