# ADR-0010: Chaves privadas cifradas com Tink + Android Keystore; perfil em DataStore

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-004, FR-005, FR-022, research R4, ADR-0008

## Contexto

As chaves privadas da identidade (ADR-0008) não podem ficar em texto claro no armazenamento. A plataforma não guarda chaves Ed25519/X25519 no Keystore no API 26.

## Decisão

- As quatro chaves (32 bytes cada) são concatenadas e **cifradas com um AEAD AES-256-GCM do Tink**, cujo keyset é protegido por uma **chave mestra no Android Keystore** (`AndroidKeysetManager`, URI `android-keystore://meshtalk_master_key`). O resultado cifrado fica no **DataStore**, em Base64.
- O perfil (nome, relay em segundo plano, onboarding concluído) também fica no **DataStore Preferences**.
- **Apagar todos os dados** limpa o DataStore, o keyset e a entrada do Keystore; no próximo uso uma identidade nova é criada.
- Não há backup do app (`allowBackup="false"`), para que as chaves não saiam do aparelho.

## Consequências

**Positivas**
- As chaves não podem ser lidas copiando os arquivos do app em outro aparelho.
- Funciona a partir do API 23.

**Negativas / riscos**
- Sem backup: trocar de aparelho significa uma identidade nova.
- Se o Keystore for invalidado (por exemplo, por mudanças no bloqueio de tela em alguns aparelhos), a identidade se perde.

## Alternativas consideradas

- **EncryptedSharedPreferences (Jetpack Security)** — biblioteca descontinuada.
- **Guardar as chaves direto no Keystore** — o Keystore não suporta Ed25519/X25519 no API 26.

## Referências

- `app/src/main/kotlin/app/meshtalk/data/identity/IdentityRepository.kt`
- `app/src/main/kotlin/app/meshtalk/data/repo/DataWiper.kt`
