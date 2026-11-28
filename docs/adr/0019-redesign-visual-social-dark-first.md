# ADR-0019: Redesenho visual com identidade social "dark-first", restrito à camada de apresentação

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: ADR-0002, ADR-0003, ADR-0004, ADR-0005, ADR-0016, FR-006 a FR-008, FR-011, FR-018, FR-026; relatório em [`UI_REFACTOR_REPORT.md`](../../UI_REFACTOR_REPORT.md)

## Contexto

A primeira versão usava o tema Material 3 padrão (cor dinâmica do sistema, tipografia Roboto, telas em lista simples). Ela funciona, mas não comunica o propósito do app: descoberta social, proximidade física e conversas espontâneas em pubs, bares, shows e festivais, quase sempre em ambientes com pouca luz.

Recebemos uma instrução de refatoração de UI/UX ("PUB Friends") inspirada em apps de descoberta social como Tinder, Bumble e Meetup, com uma regra central: **preservar o sistema e refatorar só a apresentação**. A instrução foi escrita para um app mais amplo e cita funcionalidades que **não existem** neste código: grupos e comunidades, papéis de fundador/administrador/monitor, fotos de perfil, interesses, tela de perfil, splash própria, navegação inferior e radar baseado em RSSI de BLE. A própria instrução proíbe criar módulos novos só para atender a uma recomendação visual.

## Decisão

### 1. Escopo

- A mudança fica **na camada de apresentação** (`app/.../ui/`, recursos e o tema do manifesto). Não mudam: roteador, protocolo, criptografia, transporte (Nearby Connections), banco de dados, ViewModels de negócio, rotas e parâmetros de navegação.
- O redesenho vale **só para as telas que já existem**: onboarding (nome, permissões, segundo plano), início, pessoas por perto, conversa (privada e canal), contato e configurações.
- **Não fazem parte** deste trabalho: grupos, administração, perfil com foto e interesses, navegação inferior e splash própria. Cada item vai precisar de um spec e um ADR próprios se for construído.

### 2. Sistema de design centralizado

- **Cores**: tema escuro como identidade principal, para ambientes com pouca luz. Fundo `#121216`, superfície `#1C1C24`, primária coral `#FF6B57`, secundária lilás `#A78BFA`, destaque `#FFB86B`, sucesso `#4ADE80`, aviso `#FBBF24`, erro `#EF4444`, textos `#F8FAFC` / `#A1A1AA`. Cores sem equivalente no Material 3 (sucesso, aviso, destaque) ficam num `MeshTalkColors` estendido, via `CompositionLocal`.
- A **cor dinâmica do sistema (Material You) é removida**, porque substituiria a identidade da marca.
- O **tema claro é mantido** com uma paleta da marca: o app continua seguindo a configuração clara/escura do sistema, como antes.
- **Tipografia**: Plus Jakarta Sans para títulos e nomes; Inter para texto, mensagens e botões. As duas são **fontes variáveis empacotadas localmente** (`res/font`), sob a SIL Open Font License 1.1 (licenças em `third_party/fonts/`). Roboto, a fonte do sistema, cobre glifos que faltarem. A escala de tamanhos segue a instrução (32/26/24/20/18/16/15/14/12 sp), e o tamanho de fonte do sistema é respeitado porque tudo usa `sp`.
- **Formas e espaçamento**: tokens centralizados (`Spacing` de 4 a 48 dp; cantos de 24 dp para cartões de pessoa, 16 dp para cartões e botões, 14 dp para campos). Áreas de toque de no mínimo 48 dp.
- Organização: `ui/theme/Color.kt`, `Typography.kt`, `Shape.kt`, `Dimensions.kt` e `Theme.kt` (`MeshTalkTheme` mantém o nome).

### 3. Adaptações para o que este app tem de fato

- **Avatar**: não existem fotos; o avatar mostra as **iniciais** sobre uma cor derivada do `peerId`. A mesma pessoa tem sempre a mesma cor, e nenhum dado novo é criado.
- **Radar de pessoas por perto**: os anéis representam **quantos aparelhos a mensagem atravessa** (anel interno = ligação direta, anel externo = por outros celulares), usando o `hopDistance` que já existe. O ângulo de cada avatar vem de um hash do `peerId` e **não representa direção**. O radar diz isso em texto, para não sugerir uma posição física. Não existe RSSI no app e nada foi criado para isso.
- **Cartões de pessoa**: no estilo dos apps de descoberta, mas com as informações que já existem (nome, identificador curto, alcance, verificado). **Sem swipe**, porque não há ação de negócio de "deslizar".
- **Indicador de criptografia**: só nas conversas privadas, que são de fato cifradas de ponta a ponta (ADR-0009). O canal continua marcado como público.
- **Abertura do app**: em vez de uma splash nova, o tema da janela no manifesto passa a ser escuro com o fundo da marca, o que remove o clarão branco antes do Compose desenhar. A inicialização não muda.

### 4. Animações

- Só APIs nativas do Compose (`AnimatedVisibility`, `animateColorAsState`, `animateItem`, `rememberInfiniteTransition`), com 150–300 ms.
- A varredura do radar é a única animação contínua: roda só enquanto a tela de pessoas por perto está aberta e para quando o usuário desliga as animações do sistema.
- Animações nunca mudam estado de negócio nem disparam comunicação.

### 5. Acessibilidade e offline

- Status de conexão, entrega e erro **nunca só por cor**: sempre há texto ou ícone com descrição.
- Descrições semânticas nos controles e no radar, para o TalkBack.
- Nenhuma dependência remota: fontes, ícones e imagens são locais; nenhuma biblioteca nova de rede, analytics ou configuração remota (ADR-0003 continua valendo, e `verifyNoInternetPermission` continua no build).
- **Nenhuma dependência Gradle nova**; só arquivos de fonte.

## Consequências

**Positivas**
- Identidade visual própria, legível em ambientes escuros e coerente em todas as telas.
- Cores, fontes, formas e espaçamentos num só lugar, o que facilita a manutenção.
- Nenhum risco para o protocolo, a criptografia ou os dados: a lógica não foi alterada.

**Negativas / riscos**
- O APK fica cerca de 1 MB maior por causa das fontes variáveis.
- Sem a cor dinâmica do sistema, o app não acompanha o papel de parede do usuário.
- O radar pode ser lido como mapa de distância, apesar do texto explicativo; precisa de teste com usuários.
- A animação contínua do radar gasta um pouco de bateria enquanto a tela está aberta.
- Grupos, perfis com foto e navegação inferior continuam inexistentes; a instrução original os supõe.

## Alternativas consideradas

- **Manter a cor dinâmica do Material You** — o app perderia a identidade da marca em cada aparelho.
- **Sempre escuro, ignorando o sistema** — melhor para pubs, mas removeria o tema claro que já existia; a instrução pede para preservá-lo.
- **Baixar fontes pelo Google Fonts (fontes "downloadable")** — exige internet, o que contraria o ADR-0003.
- **Criar grupos, perfil e navegação inferior agora** — mudaria regras de negócio e dados; fora do escopo de uma refatoração visual e sem autorização.
- **Radar por RSSI** — o transporte (Nearby Connections) não expõe RSSI; criar isso alteraria a camada de comunicação.

## Referências

- `app/src/main/kotlin/app/meshtalk/ui/theme/` (Color, Typography, Shape, Dimensions, Theme)
- `app/src/main/kotlin/app/meshtalk/ui/components/`
- `app/src/main/res/font/`, `third_party/fonts/`
- [`UI_REFACTOR_REPORT.md`](../../UI_REFACTOR_REPORT.md)
