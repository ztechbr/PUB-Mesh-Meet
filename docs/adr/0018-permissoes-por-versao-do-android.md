# ADR-0018: Permissões pedidas por versão do Android, sempre com explicação antes do pedido

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-026, research R8, ADR-0002, ADR-0004

## Contexto

O Nearby Connections precisa de permissões diferentes em cada versão do Android. Pedidos de localização sem explicação assustam o usuário, principalmente num app que promete privacidade. Negar uma permissão não pode deixar o app quebrado ou com tela vazia.

## Decisão

- Permissões por versão:
  - **API 26–30**: `ACCESS_FINE_LOCATION`, mais `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` (concedidas na instalação).
  - **API 31–32**: `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` e `ACCESS_FINE_LOCATION`.
  - **API 33+**: as anteriores mais `NEARBY_WIFI_DEVICES` e `POST_NOTIFICATIONS`.
  - **API 34+**: `FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_CONNECTED_DEVICE`.
- Uma tela de onboarding explica cada grupo **antes** do pedido do sistema. A explicação de localização deixa claro que o MeshTalk nunca lê nem compartilha onde a pessoa está.
- Estados globais com faixa e ação: `PermissionsMissing` (Corrigir), `RadiosOff` (Abrir configurações), `PlayServicesMissing`, `StorageLow` (menos de 50 MB livres).
- O serviço só começa quando o onboarding terminou, as permissões da malha foram concedidas e o Play Services está disponível.

## Consequências

**Positivas**
- O usuário entende por que cada permissão é pedida.
- Negar permissões leva a um estado claro com caminho para resolver, sem travar.

**Negativas / riscos**
- Localização ainda é necessária no Android ≤ 12, o que pode causar desconfiança.
- A lógica por versão precisa ser testada em aparelhos de várias versões.

## Alternativas consideradas

- **Pedir tudo de uma vez, sem explicação** — taxa de recusa maior.
- **Exigir Android 12+ para evitar localização** — exclui muitos aparelhos (ADR-0002).

## Referências

- `app/src/main/kotlin/app/meshtalk/system/SystemStatus.kt` → `MeshPermissions`, `SystemStatusMonitor`
- `app/src/main/kotlin/app/meshtalk/ui/onboarding/OnboardingScreens.kt` → `PermissionsScreen`
- `app/src/main/kotlin/app/meshtalk/ui/components/StatusBanner.kt`
