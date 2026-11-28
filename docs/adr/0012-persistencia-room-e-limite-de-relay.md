# ADR-0012: Persistência local em Room; armazenamento de relay limitado a 10 MB, descartando os mais antigos

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-021, FR-022, FR-023, FR-027, spec (Esclarecimentos, Q5), research R6

## Contexto

Histórico, contatos e mensagens carregadas para outros precisam sobreviver a reinícios e ficar só no aparelho. Sem limite, uma malha movimentada (ou alguém inundando a rede) poderia encher o celular de estranhos.

## Decisão

- **Room (SQLite)** com as tabelas `peer`, `conversation`, `message`, `relay_item` e `seen_packet` (ver `data-model.md`). Flows do Room alimentam a UI.
- Existe sempre exatamente uma conversa `channel:nearby`, criada na abertura do banco.
- Apagar uma conversa apaga as mensagens em cascata.
- **Armazenamento de relay**: total de `sizeBytes` ≤ **10.485.760 bytes** (esclarecido). Cada inserção é uma transação que primeiro apaga os itens com `receivedAt` mais antigo até o novo caber. A regra fica em `RelayPolicy` (`:core`) e é usada tanto pela versão em memória quanto pela do Room.
- As mensagens do próprio usuário ficam em `message` e **não** contam no limite (ADR-0006).
- O banco não é cifrado com SQLCipher: a criptografia de arquivos do Android já protege os dados em repouso, e o conteúdo carregado para outros já está cifrado fim a fim.

## Consequências

**Positivas**
- Uso de disco previsível; inundações não enchem o aparelho.
- A mesma regra de descarte é testada no JVM e no Room.

**Negativas / riscos**
- Em malhas muito movimentadas, mensagens antigas carregadas para outros podem ser descartadas antes de chegar.
- Mudanças de esquema antes do lançamento foram feitas sem migração; depois do lançamento, toda mudança precisa de migração do Room.

## Alternativas consideradas

- **50 MB** — mais capacidade, mais espaço ocupado em todo aparelho.
- **Limite por quantidade (1.000 mensagens), recusando novas** — mais simples, mas mensagens novas perderiam para as antigas.
- **SQLDelight** — serviria; Room é o padrão mais comum com Compose.

## Referências

- `app/src/main/kotlin/app/meshtalk/data/db/`
- `core/src/main/kotlin/app/meshtalk/core/relay/RelayStore.kt` → `RelayPolicy`
- `app/src/main/kotlin/app/meshtalk/data/repo/RoomRelayStore.kt`
- Testes: `RelayPolicyTest.kt`, `app/src/androidTest/.../DaoTest.kt`
