# ADR-0014: Verificação presencial com código de 12 dígitos e QR; aviso quando um nome verificado é reutilizado

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-019, FR-020, User Story 4, research R4, ADR-0008

## Contexto

Sem autoridade central, a única forma de saber que "Ben" é mesmo o Ben é confirmar pessoalmente. Como nomes não são únicos, alguém pode usar o nome de outra pessoa para se passar por ela.

## Decisão

- **Código de verificação**: SHA-256 das chaves públicas das duas pessoas, **ordenadas byte a byte** e concatenadas, reduzido a **12 dígitos em 3 grupos de 4** (`4821 0937 5512`). A ordenação faz o código ser igual nos dois aparelhos.
- O mesmo código aparece como **QR code** (gerado com ZXing core, offline). A leitura pela câmera é opcional e ainda não foi feita (T062).
- Depois de comparar os códigos, o usuário marca o contato como **verificado**; o selo aparece na lista de pessoas e no topo da conversa.
- **Colisão de nome**: se uma identidade *não verificada* usa o mesmo nome (ignorando maiúsculas e espaços) de uma pessoa *verificada*, ela é mostrada como pessoa separada e aparece um aviso: "Esta não é a pessoa X que você verificou".

## Consequências

**Positivas**
- Protege contra falsificação de identidade por nome.
- Funciona totalmente offline.

**Negativas / riscos**
- Exige encontro presencial; quem nunca se encontrou não tem verificação.
- Sem a leitura do QR, a comparação é feita lendo os dígitos.

## Alternativas consideradas

- **Confiar só no nome + identificador curto** — 4 caracteres hexadecimais podem coincidir.
- **Rede de confiança (assinaturas de terceiros)** — complexa demais para a v1.

## Referências

- `core/src/main/kotlin/app/meshtalk/core/crypto/VerificationCode.kt`
- `app/src/main/kotlin/app/meshtalk/data/repo/PeerRepository.kt` → `findNameCollisions`
- `app/src/main/kotlin/app/meshtalk/ui/contact/Contact.kt`
- Testes: `CryptoTest.kt`, `PeerRepositoryCollisionTest.kt`
