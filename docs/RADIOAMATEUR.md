# Modo Radioamador

Módulo para estações de radioamador, 100% offline (dados no Room, sem rede).

## Cadastro de estação

Em **Radioamador → Nova estação / Editar**:

| Campo | Regra |
| --- | --- |
| Indicativo | Obrigatório. |
| Nome da estação | Opcional. |
| Locator Maidenhead | Opcional se informar coordenadas; aceita 4, 6 ou 8 caracteres, com ou sem maiúsculas (vira a forma canônica: campo/quadrado maiúsculos, subsquadrado minúsculo; ex.: `GG52rj`). Inválido → "Locator inválido. Use 4, 6 ou 8 caracteres, por exemplo GG66qk." |
| Latitude / Longitude | Graus decimais, vírgula ou ponto (`-23,55` / `-46,63`). Faixa −90..90 e −180..180. |
| Altitude | Metros, opcional (−500..10000). |
| Observações | Texto livre. |

Regras de consistência:
- Se informar **só o locator**, o centro da célula do locator é usado como coordenada.
- Se informar **só latitude/longitude**, o locator de 6 caracteres é derivado delas.
- Se informar os dois, ambos são mantidos (cálculos usam as coordenadas informadas).
- Sem locator e sem coordenadas → erro "Informe o locator Maidenhead ou a latitude e a longitude da estação."

Ações por estação: **Definir como ativa** (origem dos cálculos), **Editar**, **Excluir** (com confirmação). Excluir a estação ativa limpa a seleção.

## Locator Maidenhead

Implementação em `geo/Maidenhead.kt`:

- 4 caracteres: campo (20°×10°) + quadrado (2°×1°): `GG66`.
- 6 caracteres: subsquadrado 24×24 (`a`–`x`, 5′×2,5′): `GG66qk`.
- 8 caracteres: quadrado estendido 10×10 dígitos (0,5′×0,25′ = ~0,9 km × 0,46 km no equador): `GG66qk47`.
- `normalize(texto)` valida formato e devolve a forma canônica; `fromLatLon(lat, lon, precisão)` gera o locator; `toPosition/toGeoPoint` devolvem o **centro da célula**.
- Testes em `GeoTest` cobrem conversões, validação, ida e volta e centros de célula.

## Cálculo de azimute e distância

Com uma **estação ativa** e o **locator de destino** informado, "Calcular" mostra:

- Origem (indicativo e locator) e destino (locator canônico);
- **Azimute inicial** (com a direção cardeal no sistema escolhido — 8/16/32 pontos);
- **Azimute inverso** (azimute inicial + 180°, normalizado);
- **Distância geodésica** em km (Vincenty no elipsoide WGS84, fallback esférico perto de antípodas);
- Botão **Apontar para esta direção**: abre o Apontamento guiado já com o azimute desejado e o rótulo "Destino …".

Erros tratados: locator de destino inválido; ausência de estação ativa com localização; impossibilidade de calcular.

## Apontamento guiado

Tela **Apontamento** (também acessada a partir de Radioamador e Repetidoras):

1. Informe o azimute desejado (0 a 360) e toque em **Usar este azimute** (ou chegue com o valor já preenchido).
2. Gire o telefone: o painel mostra direção desejada, direção atual, diferença angular e a instrução ("Faltam 20 graus no sentido horário.").
3. Ao entrar na tolerância configurável (3°, 5°, 10° ou 15°), com leitura **estável** e calibração suficiente, o estado muda para **"Direção alinhada"**.
4. Se a leitura estiver instável ou a calibração baixa/não confiável, o estado é **"Leitura instável — alinhamento não confirmado"** e o aplicativo **nunca** declara alinhamento.
5. Botão **"Consultar orientação"** lê tudo pelo leitor de tela; o estado usa região "live" educada; vibrações opcionais de alinhamento e alvo (≤ 1°).

A tolerância pode ser alterada ali mesmo ou em Configurações → Apontamento guiado.

Referencial: o azimute atual segue o referencial escolhido em Configurações (magnético ou geográfico) e a tela sempre mostra qual está em uso. Para apontar para o azimute geográfico calculado, use Norte geográfico com localização definida (veja [SENSORS.md](SENSORS.md)).
