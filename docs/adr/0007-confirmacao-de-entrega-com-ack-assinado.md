# ADR-0007: Confirmação de entrega com ACK assinado, que também limpa as cópias nos relays

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-011, FR-023, ADR-0005, ADR-0006

## Contexto

O remetente precisa ver "Entregue" (FR-011). Os aparelhos intermediários devem apagar o que carregam assim que a mensagem chega (FR-023), em vez de esperar 24 h. Um ACK falso não pode marcar como entregue algo que não foi.

## Decisão

- Ao receber e validar uma mensagem privada, o destinatário cria um **ACK** e o inunda pela malha. O ACK é assinado com Ed25519 sobre `ackedMessageId ‖ cabeçalho (sem saltos)`.
- Qualquer aparelho que vê um ACK **com assinatura válida** apaga o item de relay correspondente. Só o remetente original marca a mensagem como `DELIVERED`.
- Para verificar a assinatura, é preciso conhecer as chaves de quem enviou o ACK (vindas de um ANNOUNCE). Sem as chaves, o ACK é repassado, mas não apaga nada.
- O destinatário também guarda o próprio ACK como item de relay, para que ele chegue ao remetente depois, via inventário, se os dois não estiverem ligados.
- Postagens do canal não têm ACK por destinatário: ficam "Enviado para a malha" quando chegam a pelo menos um vizinho.

## Consequências

**Positivas**
- "Entregue" é confiável: só o destinatário real consegue gerar o ACK.
- Os relays liberam espaço cedo.

**Negativas / riscos**
- Um ACK é um pacote extra por mensagem.
- Relays sem as chaves de quem confirmou mantêm a cópia até expirar.

## Alternativas consideradas

- **ACK sem assinatura** — qualquer um poderia apagar cópias ou falsificar "Entregue".
- **Sem ACK (só expiração)** — sem status de entrega e com cópias ocupando espaço por 24 h.

## Referências

- `MeshRouter.sendAck`, `MeshRouter.onAck`
- `specs/001-offline-mesh-messaging/contracts/wire-protocol.md` → ACK
