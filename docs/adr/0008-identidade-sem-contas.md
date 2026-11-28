# ADR-0008: Identidade criada no aparelho, sem contas, derivada das chaves

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-003 a FR-006, research R4, ADR-0009, ADR-0010, ADR-0014

## Contexto

Não existe servidor nem autoridade central, então não dá para ter contas ou login. Os nomes de exibição não são únicos. Ainda assim cada pessoa precisa de uma identidade estável que outras possam reconhecer e com a qual possam se comunicar com segurança.

## Decisão

- No primeiro uso, o aparelho gera um par **Ed25519** (assinatura) e um par **X25519** (acordo de chaves).
- **`peerId` = primeiros 16 bytes de SHA-256(chave pública de assinatura ‖ chave pública de acordo)**. Como é derivado das chaves, ninguém pode alegar um `peerId` sem ter as chaves; ANNOUNCEs com `peerId` que não bate com as chaves são descartados.
- **Identificador curto** = 4 primeiros caracteres hexadecimais do `peerId`, em maiúsculas (`#A3F9`), mostrado ao lado do nome para diferenciar pessoas com o mesmo nome.
- Nome de exibição de 1 a 32 caracteres, sem caracteres de controle, que pode ser trocado a qualquer momento sem mudar a identidade.
- A identidade dura até o usuário usar "Apagar todos os dados".

## Consequências

**Positivas**
- Sem cadastro: o usuário escolhe um nome e começa a usar.
- Impossível falsificar um `peerId`.

**Negativas / riscos**
- Perder o aparelho ou apagar os dados significa perder a identidade, sem recuperação.
- O identificador curto de 4 caracteres pode coincidir entre pessoas; ele ajuda a diferenciar, mas a garantia vem da verificação presencial (ADR-0014).

## Alternativas consideradas

- **Contas com servidor** — impossível offline.
- **ID aleatório separado das chaves** — permitiria alegar o ID de outra pessoa.
- **Uma única chave para assinar e cifrar** — misturar usos de chave é má prática.

## Referências

- `core/src/main/kotlin/app/meshtalk/core/crypto/IdentityKeys.kt`
- `core/src/main/kotlin/app/meshtalk/core/model/Ids.kt`
