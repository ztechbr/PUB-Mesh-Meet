# ADR-0005: Roteamento por inundação store-and-forward, com deduplicação, limite de 7 saltos e vida de 24 h

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-012, FR-014, FR-015, FR-016, spec (Esclarecimentos, Q4), research R3, ADR-0006, ADR-0007

## Contexto

As malhas são pequenas (cerca de 50 aparelhos) e mudam o tempo todo: pessoas entram e saem do alcance. O destinatário pode estar fora de alcance no momento do envio. Mensagens não podem circular para sempre.

## Decisão

Inundação (flooding) com armazenamento e reenvio:

- Todo pacote roteado tem `messageId` aleatório de 128 bits, `hopsRemaining` começando em **7** e `expiresAt = createdAt + 24 h` (esclarecido).
- Ao receber: descarta se inválido, expirado ou **já visto** (`SeenStore`). Senão, registra o id, entrega ao app se for o destinatário, e — se `hopsRemaining > 0` e o pacote não for só para este aparelho — decrementa, **guarda** como item de relay (exceto ANNOUNCE) e reenvia para todos os vizinhos, menos o de origem.
- Nunca reenvia com `hopsRemaining = 0`. Isso permite no máximo **7 aparelhos intermediários**; a distância de um par vai de 1 a 8 (`7 − hopsRemaining + 1`).
- Ids vistos ficam guardados por 25 h (vida + folga de relógio) e depois são apagados. Uma varredura a cada 5 minutos apaga itens expirados.
- Pacotes com `expiresAt` além de `createdAt + 24 h + 5 min` são rejeitados.

## Consequências

**Positivas**
- Não precisa de tabelas de rota; sobrevive a mudanças constantes na topologia.
- Simples de testar: cada nó trata cada pacote no máximo uma vez.
- Junto com a sincronização de inventário (ADR-0006), cobre a entrega para quem estava fora de alcance.

**Negativas / riscos**
- Mais tráfego que roteamento direcionado; aceitável na escala de ~50 aparelhos.
- O limite de 7 saltos impede alcançar quem está mais longe que isso.
- Relógios muito errados podem fazer pacotes expirarem cedo ou serem rejeitados.

## Alternativas consideradas

- **AODV/DSR (rotas sob demanda)** — frágeis quando as pessoas se movem, complexos.
- **Gossip probabilístico** — menos tráfego, mas sem garantia de entrega (arrisca SC-004).
- **Spray-and-wait (DTN)** — bom para redes muito esparsas, exagerado nesta escala.

## Referências

- `core/src/main/kotlin/app/meshtalk/core/routing/MeshRouter.kt`
- Testes: `core/src/test/.../sim/MultiHopTest.kt`, `HopLimitAndDedupTest.kt`, `StoreAndForwardTest.kt`
- `specs/001-offline-mesh-messaging/contracts/wire-protocol.md`
