# ADR-0015: Serviço em primeiro plano ligado por padrão, com busca intermitente para economizar bateria

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-024, FR-025, SC-008, spec (Esclarecimentos, Q2), research R7

## Contexto

Uma malha só funciona bem se a maioria dos aparelhos repassa mensagens, inclusive com o app fechado. O Android mata trabalho em segundo plano comum (Doze, limites de execução desde o API 26). A meta de bateria é no máximo 5% por hora em segundo plano.

## Decisão

- Um **serviço em primeiro plano** (`MeshService`, tipo `connectedDevice` no API 34+) controla o transporte e o roteador. Ele mostra a notificação fixa "MeshTalk está repassando mensagens" com o botão **Parar**.
- O relay em segundo plano vem **ligado por padrão** depois do onboarding (esclarecido) e pode ser desligado pela notificação ou nas Configurações. Desligado, o app só se conecta enquanto está aberto.
- Depois de reiniciar o aparelho, o serviço volta **só se** o usuário deixou o relay ligado (`BootReceiver`).
- **Busca intermitente**: com o app visível, busca e anúncio contínuos. Com o app fora da tela (acompanhado por `ProcessLifecycleOwner`, o que inclui tela apagada), o anúncio continua, mas a busca roda **20 s a cada 60 s**. As ligações existentes continuam abertas.

## Consequências

**Positivas**
- A malha continua funcionando com o app fechado.
- A busca intermitente é a maior economia de bateria disponível.
- O usuário sempre sabe que o app está rodando (notificação) e pode parar.

**Negativas / riscos**
- Notificação permanente pode incomodar.
- Com os dois aparelhos fora da tela, achar um ao outro pode levar até ~60 s (SC-002 foi ajustado).
- A meta de 5%/h ainda precisa ser medida em aparelhos reais (quickstart V15).

## Alternativas consideradas

- **WorkManager periódico** — intervalo mínimo de 15 min, não mantém ligações.
- **Só com o app aberto** — contraria a escolha de deixar o relay ligado por padrão.
- **Desligado por padrão / perguntar no onboarding** — malha mais fraca.

## Referências

- `app/src/main/kotlin/app/meshtalk/service/MeshService.kt`, `MeshController.kt`, `BootReceiver.kt`, `Notifications.kt`
- `NearbyTransport.setLowPower`
