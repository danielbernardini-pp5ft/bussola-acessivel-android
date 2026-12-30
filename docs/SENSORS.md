# Sensores e processamento

## Posição padrão do telefone

> **Telefone na horizontal, tela voltada para cima, borda superior apontando para frente, aparelho paralelo ao solo.**

O azimute indicado é a direção para onde aponta a **borda superior** do telefone (eixo +Y natural do aparelho em retrato), mesmo que a tela esteja em outra rotação do sistema. O ângulo é normalizado para [0°, 360°): 0° = Norte, 90° = Leste, 180° = Sul, 270° = Oeste.

A "inclinação do telefone" exibida (`tiltDeg`) é o quanto a borda superior está levantada em relação ao horizonte: positiva quando a borda superior sobe. Ela é usada no apontamento de antenas (inclinação física), não é elevação geográfica.

## Sensores identificados e estratégia

`AndroidCompassDataSource.availability()` consulta o `SensorManager` e registra:

| Sensor Android | Uso |
| --- | --- |
| `TYPE_ROTATION_VECTOR` (vetor de rotação) | **Fonte preferida.** Fusão do Android (acelerômetro, giroscópio e magnetômetro). |
| `TYPE_MAGNETIC_FIELD` (magnetômetro) | Diagnóstico de magnitude e interferência (com rotação) ou cálculo junto com o acelerômetro (alternativa). |
| `TYPE_ACCELEROMETER` | Alternativa com magnetômetro; também detecta apoio/estabilidade. |
| `TYPE_GYROSCOPE` | Informado no diagnóstico; compõe o vetor de rotação. |
| `TYPE_ORIENTATION` (antigo) | Apenas informado no diagnóstico (não usado). |
| `TYPE_GAME_ROTATION_VECTOR` | Apenas informado no diagnóstico (não usa o magnetômetro; não serve para bússola). |

- Fonte escolhida: `ROTATION_VECTOR` se existir; senão `ACCEL_MAG` (magnetômetro + acelerômetro). Se nenhuma existir, o estado é `Unavailable` com mensagem acessível indicando o que falta ("Magnetômetro indisponível. A bússola não pode determinar o norte.", etc.).
- A lista de sensores encontrados e a fonte usada aparecem na tela Bússola e em Configurações → Sensores do aparelho.

## Cálculo

Implementação em `compass/CompassProcessor.kt` e `compass/OrientationMath.kt` (Kotlin puro):

### Vetor de rotação
- A matriz de rotação 3×3 é construída a partir de `values[0..2]` (normalizados) e, se presentes, do componente escalar `values[3]` e da estimativa de precisão de rotação do eixo Z `values[4]`.
- Azimute magnético: ângulo do vetor +Y do aparelho projetado no plano horizontal em relação ao norte magnético.
- Inclinação: `asin(R[7])` — componente vertical do eixo +Y (borda superior).
- A precisão de rotação do vetor (se informada pelo sensor) é combinada conservadoramente com o estado de precisão do Android.

### Acelerômetro + magnetômetro
- `gravity = lowPass(acelerômetro)` (filtro passa-baixa), `R = getRotationMatrix(gravity, magnetômetro)`, `getOrientation` → azimute em radianos relativo ao eixo Z; o azimute é corrigido para a borda superior (+Y) somando 90°; a inclinação vem de `R[7]`.

### Validação de dados
- Valores NaN/infinitos, vetores nulos/curtos, matriz não ortogonal ou leituras antigas (> 1 s entre acelerômetro e magnetômetro) são descartados. Sem dados válidos, nenhuma leitura é emitida e a tela mostra "Aguardando a primeira leitura…".

### Filtragem e estabilidade
- **Filtro circular adaptativo** no azimute: fator de suavização aumenta com a variação (jitter) das últimas leituras; leituras muito oscilantes são suavizadas mais, leituras estáveis acompanham o movimento com rapidez. O azimute é filtrado por vetor (seno/cosseno) para evitar problemas na passagem 359°→0°.
- **Estabilidade** calculada por uma janela recente de leituras (desvio/variação circular):
  - `STABLE` — variação pequena: permite declarar alinhamento no apontamento;
  - `MODERATE` — oscilação moderada: não confirma alinhamento;
  - `UNSTABLE` — oscilação grande (telefone em movimento/trepidando);
  - `UNKNOWN` — menos de 3 leituras na janela.
- Ao mudar de posição/agitar, a leitura demora alguns ciclos para voltar a `STABLE` — é intencional (evita declarar alinhamento durante movimento).

### Interferência magnética
- A magnitude do campo (`|B|`) em µT é monitorada quando o magnetômetro está presente. Fora do intervalo típico do campo terrestre na superfície (~20–70 µT) ou com variações bruscas, `magneticInterference = true`, a tela mostra aviso textual e orientação: afastar ímãs, metais, alto-falantes, cabos de energia, alto-falantes e estruturas metálicas.
- É uma heurística: não substitui o estado de precisão do Android.

### Calibração
- O aplicativo **usa o estado de precisão informado pelo Android** (`SENSOR_STATUS_UNRELIABLE/LOW/MEDIUM/HIGH`) para rotação/magnetômetro (e pior dos dois no modo acelerômetro+magnetômetro). `UNKNOWN` é mostrado como "não informada pelo sistema".
- O Android recalibra automaticamente com movimentos em forma de oito; o aplicativo **não** inicia nem força calibração e **nunca** declara "calibrado" sem o estado do sistema. Orientações acessíveis estão no diálogo "Como calibrar a bússola".

## Referenciais de norte

- **Norte magnético** (padrão): azimute direto do magnetômetro.
- **Norte geográfico (verdadeiro):** `azimuteVerdadeiro = azimuteMagnético + declinação`, com declinação em graus (positiva para Leste) calculada por `android.hardware.GeomagneticField(latitude, longitude, altitude, data)` a partir da localização do observador (Configurações; ou estação ativa, para satélites).
- Sem localização definida ou se a declinação não puder ser calculada, o aplicativo **mantém o norte magnético** e informa no aviso da tela: "Localização não definida. Usando norte magnético. Defina latitude e longitude em Configurações."
- O referencial aplicado é exibido em todas as telas de bússola/apontamento (`Norte magnético` / `Norte geográfico`, com a declinação atual quando aplicável).
- **Cuidado de coerência:** os azimutes calculados de estações, antenas e repetidoras são azimutes **geográficos** (geodesia WGS84). Se o apontamento estiver em norte magnético, a comparação direta com esses alvos tem o erro da declinação local; para apontar com precisão use o referencial Norte geográfico com a localização do observador definida.

## Limitações de hardware

- A precisão real depende do magnetômetro e da calibração feita pelo sistema; perto de metais/ímãs a bússola pode errar dezenas de graus.
- A inclinação pelo vetor de rotação/gravidade tem precisão de poucos graus e é afetada por aceleração do telefone; não substitui instrumento calibrado.
- Em aparelhos sem vetor de rotação e sem magnetômetro ou acelerômetro, a bússola fica indisponível e o aplicativo informa acessivelmente.
- Leituras com o telefone muito inclinado (fora da posição horizontal) reduzem a qualidade do azimute; o aplicativo mantém o cálculo pela borda superior, mas recomenda a posição horizontal.
