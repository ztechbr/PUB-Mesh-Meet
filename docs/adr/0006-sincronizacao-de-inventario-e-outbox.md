# ADR-0006: Sincronização por inventário ao conectar, e outbox derivada do histórico

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-012, FR-027, SC-005, ADR-0005, ADR-0012

## Contexto

A inundação só alcança quem está ligado no momento. Para entregar a quem chega depois (store-and-forward), dois aparelhos que acabam de se conectar precisam descobrir o que falta a cada um. As mensagens do próprio usuário também precisam ser reofertadas, mas não podem contar no limite do armazenamento de relay (FR-027).

## Decisão

- Ao abrir uma ligação, cada lado envia um **INVENTORY** (só na ligação, nunca repassado) com os ids de seus itens de relay não expirados **mais** suas próprias mensagens pendentes. O outro lado responde com um **REQUEST** com os ids que nunca viu, e recebe os frames.
- Listas são divididas em blocos de 400 ids para caber em 8 KiB.
- A **outbox não é uma tabela separada**: é o conjunto de mensagens próprias `OUTGOING`, não expiradas, que estão `SENDING` (privadas) ou no canal compartilhado. Quando um vizinho pede uma delas, o roteador **reconstrói** o frame com o mesmo `messageId` e `createdAt`; os receptores deduplicam pelo id.
- Mensagens próprias ficam no histórico do usuário, não no armazenamento de relay, então não contam no limite de 10 MB.

## Consequências

**Positivas**
- Entrega a quem entra no alcance depois, dentro das 24 h.
- Nenhum dado duplicado para guardar as mensagens próprias.
- Quem chega tarde também recebe as postagens do canal (Story 3, AS2).

**Negativas / riscos**
- Mensagens privadas reconstruídas são cifradas de novo, com outra chave efêmera: os bytes mudam, embora o id e o conteúdo sejam os mesmos.
- Se as chaves do destinatário forem perdidas, a mensagem pendente não pode ser reconstruída.
- O inventário completo é enviado a cada conexão; com muitos itens, isso custa alguns frames extras.

## Alternativas consideradas

- **Guardar o frame próprio no armazenamento de relay** — contaria no limite de 10 MB, contra o FR-027.
- **Tabela de outbox separada** — duplicaria dados que já estão em `message`.
- **Filtros de Bloom em vez de listas de ids** — economizam bytes, mas trazem falsos positivos e complexidade desnecessária nesta escala.

## Referências

- `MeshRouter.sendInventory`, `onInventory`, `onRequest`, `rebuildOwnFrame`
- `core/src/main/kotlin/app/meshtalk/core/routing/Stores.kt` → `Outbox`
- `app/src/main/kotlin/app/meshtalk/data/repo/MessageRepository.kt`
