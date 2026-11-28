# ADR-0013: Um único canal compartilhado "Nearby", aberto, com texto assinado

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-017, FR-018, spec (Esclarecimentos, Q3), User Story 3

## Contexto

Grupos e emergências precisam de um jeito de falar com todos por perto de uma vez ("O ponto de encontro é o portão norte"). Canais protegidos por senha aumentariam muito o escopo da v1.

## Decisão

- A v1 tem **um único canal "Nearby", aberto a todos no alcance** (esclarecido). Canais com senha e grupos privados ficam para depois.
- As postagens viajam em **texto claro, assinadas com Ed25519** sobre `cabeçalho ‖ texto ‖ 0x00 ‖ nome`. Elas são repassadas e guardadas como as mensagens privadas e chegam a quem entra depois, dentro das 24 h.
- Se as chaves do remetente são conhecidas e a assinatura falha, a postagem é descartada **e não é repassada**. Se as chaves ainda não são conhecidas, ela aparece como "remetente não verificado".
- A UI deixa claro que o canal é público (aviso fixo no topo da conversa).

## Consequências

**Positivas**
- Simples, útil em emergências: estranhos conseguem se comunicar.
- Postagens falsificadas em nome de alguém conhecido são bloqueadas.

**Negativas / riscos**
- Qualquer pessoa no alcance lê tudo o que é postado.
- Spam é possível; o limite de 10 MB e a vida de 24 h reduzem o impacto, mas não há moderação.

## Alternativas consideradas

- **Canal aberto + canais com senha** — mais útil para grupos, muito mais escopo.
- **Só canais com senha** — privado, mas estranhos não se alcançam numa crise.

## Referências

- `MeshRouter.sendChannel`, `MeshRouter.onChannel`
- Teste: `core/src/test/.../sim/ChannelTest.kt`
