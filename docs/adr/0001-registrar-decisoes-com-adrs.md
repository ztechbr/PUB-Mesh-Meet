# ADR-0001: Registrar decisões de arquitetura com ADRs

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: todos os ADRs

## Contexto

O MeshTalk foi especificado com Spec Kit (`specs/001-offline-mesh-messaging/`). As decisões estão espalhadas entre `spec.md` (esclarecimentos), `plan.md`, `research.md` (R1–R10) e ajustes feitos durante a implementação. Quem chega ao projeto precisa saber **o que** foi decidido, **por que**, e o que foi rejeitado, sem ler tudo isso.

## Decisão

Cada decisão de arquitetura relevante vira um ADR curto em `docs/adr/`, numerado em sequência (`NNNN-titulo.md`), no formato de [`template.md`](template.md): Contexto, Decisão, Consequências, Alternativas, Referências.

- ADRs não são editados depois de aceitos, a não ser para correções pequenas. Uma mudança de decisão gera um **novo** ADR que marca o anterior como "Substituído por ADR-XXXX".
- O índice fica em [`README.md`](README.md).
- `research.md` continua sendo a pesquisa da feature; os ADRs são o registro permanente.

## Consequências

**Positivas**
- Histórico claro das decisões e dos motivos.
- Revisões de código podem citar o ADR em vez de repetir a discussão.

**Negativas / riscos**
- Exige disciplina para criar um ADR quando uma decisão muda.

## Alternativas consideradas

- **Só `research.md`** — é por feature e mistura pesquisa com decisão; difícil de achar depois.
- **Wiki externa** — fica fora do repositório e se desatualiza em relação ao código.
