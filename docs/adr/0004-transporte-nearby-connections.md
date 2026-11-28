# ADR-0004: Transporte via Google Nearby Connections (P2P_CLUSTER) atrás de uma interface `Transport`

- **Status**: Aceito
- **Data**: 2026-11-28
- **Relacionado a**: FR-007, FR-008, research R1, ADR-0005, ADR-0017

## Contexto

Os celulares precisam se encontrar e trocar bytes diretamente, sem infraestrutura. Construir isso sobre BLE GATT e Wi-Fi Direct puros dá meses de trabalho com comportamentos diferentes por fabricante. Uma malha precisa de ligações muitos-para-muitos.

## Decisão

- Usar a **API Google Nearby Connections** (`play-services-nearby`) com a estratégia **`P2P_CLUSTER`**, a única que permite várias conexões em qualquer direção.
  - Service ID `app.meshtalk.v1`. O nome do endpoint é o `peerId` em hexadecimal.
  - Conexões são aceitas automaticamente: a confiança é fim a fim (ADR-0008/0009), não por ligação.
  - Para reduzir pedidos simultâneos, o lado com o nome menor pede a conexão primeiro e o outro tenta depois de 8 s.
  - Payloads do tipo BYTES (cada frame ≤ 8 KiB, ADR-0011).
- Todo o transporte fica atrás da interface **`Transport`** no módulo `:core` (`start`, `stop`, `send`, `events`, `setLowPower`). O roteador nunca conhece o Nearby.
- O Nearby só alcança **vizinhos diretos**. A entrega em vários saltos é responsabilidade do roteador (ADR-0005).

## Consequências

**Positivas**
- Descoberta por BLE/Bluetooth Classic e dados por Bluetooth ou Wi-Fi, trocados automaticamente, sem internet.
- Funciona no Android 8.0+.
- A interface permite testar toda a malha sem rádio (`SimulatedTransport`) e trocar ou somar transportes no futuro.

**Negativas / riscos**
- Exige Google Play Services instalado (não funciona em aparelhos sem GMS). O app mostra o estado `PlayServicesMissing`.
- Não roda em emuladores: precisa de aparelhos físicos para validar.
- O comportamento pode variar entre fabricantes e versões antigas.

## Alternativas consideradas

- **BLE GATT puro** — sem Play Services, mas vazão de ~20–100 kB/s, fragmentação própria e muitos problemas por fabricante. Fica como alternativa futura atrás de `Transport`.
- **Wi-Fi Direct puro** — diálogos de confirmação em muitos aparelhos, grupos ruins, gasto alto de bateria.
- **Wi-Fi Aware (NAN)** — ausente em muitos aparelhos de entrada.

## Referências

- `core/src/main/kotlin/app/meshtalk/core/transport/Transport.kt`
- `app/src/main/kotlin/app/meshtalk/transport/nearby/NearbyTransport.kt`
