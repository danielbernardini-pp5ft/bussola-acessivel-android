# Antenas

Cadastro, orientação da frente, inclinação e segurança de leitura. Tudo offline.

## Cadastro

Em **Antenas → Nova antena / Editar**:

- **Nome** (obrigatório).
- **Tipo:** Yagi, Quadra cúbica, Dipolo, Vertical, Log-periódica, Loop ou **Outras** (com tipo personalizado obrigatório).
- **Banda** (ex.: 20 m), **Frequência** (MHz, opcional), **Ganho** (dBi, opcional), **Polarização** (texto livre, ex.: horizontal/vertical/circular), **Altura de instalação** (m, opcional), **Azimute de referência** (0–360°, opcional), **Observações**.
- **Orientação da frente** (`frontOffsetDeg`, obrigatória, padrão 0°): giro no sentido horário da frente (sentido de máxima irradiação) em relação à **marca de referência** física da antena:
  - Mesma direção da marca (0°);
  - Direção oposta à marca (180°) — ex.: marca no refletor de uma Yagi;
  - 90° no sentido horário; 90° no sentido anti-horário (270°);
  - Outro valor (0 a 359,9°).
- **Inclinação desejada** (`desiredElevationDeg`, opcional, −90° a 90°; positivo = frente levantada).

## Modelo de orientação (documentado e testado)

A antena não tem "azimute automático": a frente depende da montagem (diretores/refletor). O aplicativo adota:

- **Marca de referência:** eixo físico onde a **borda superior do telefone** é encostada, apontando no sentido da marca. O telefone fica na horizontal, tela para cima, como na bússola.
- **`frontOffsetDeg`:** giro da frente em relação à marca, no sentido horário, vendo a antena de cima.
- **Fórmulas:**
  - `azimuteDaFrente = azimuteDoTelefone + frontOffsetDeg`
  - `telefoneNecessário = azimuteDesejadoDaFrente − frontOffsetDeg` (normalizados em [0, 360))

Exemplo: Yagi com a marca apontando para o refletor → frente oposta à marca (180°). Deseja frente = 100° → telefone deve indicar 280°; se o telefone indicar 270°, a frente está em 90° → faltam 10° no sentido horário.

Para identificar a frente (mostrado na própria tela de apontamento):
- **Yagi:** frente = lado dos diretores (elementos mais curtos e numerosos); refletor (mais longo) atrás.
- **Quadra cúbica:** como na Yagi, refletor atrás e elementos mais curtos na frente.
- **Log-periódica:** frente = lado dos elementos mais curtos.
- **Dipolo:** irradiação máxima perpendicular ao fio, nos dois sentidos — depende da montagem.
- **Vertical:** irradia em todas as direções no plano horizontal; azimute/inclinação servem como referência de montagem.
- **Loop / Outras:** frente conforme a montagem definida no cadastro.

## Apontamento de antena

Fluxo: **Antenas → Apontar antena** (ou cartão → Apontar).

1. Se o cadastro tem azimute de referência, ele é preenchido como frente desejada (editável). Se tem inclinação desejada, ela é preenchida (editável).
2. Informe a **frente desejada** (0–360°) → **Usar este azimute**.
3. O painel mostra:
   - estado (Girar no sentido horário/anti-horário, Direção alinhada, Leitura instável — alinhamento não confirmado, Sensores indisponíveis);
   - instrução "Faltam X graus no sentido horário/anti-horário." e a diferença;
   - **frente da antena agora** (telefone + offset), **frente desejada**;
   - **azimute que o telefone deve indicar (na marca de referência)** e o azimute atual do telefone.
4. **Inclinação:** informe a inclinação desejada (−90° a 90°) → **Usar esta inclinação**. São exibidos inclinação atual do telefone (borda superior em relação ao horizonte), desejada, diferença e instrução ("Aumente/Diminua a inclinação em X graus." / "Inclinação alinhada.").
5. Tolerância de alinhamento (3/5/10/15°) compartilhada com o apontamento guiado; alinhamento só é declarado com leitura estável e calibração suficiente (mesma regra do `PointingGuidance`).
6. Feedback tátil (vibração ao alinhar e ao atingir o alvo ≤ 1°) e botão **Consultar orientação** pelo leitor de tela.

### Limitações do uso do telefone como instrumento

- **Inclinação** é medida pelo vetor de gravidade/rotação do telefone (precisão de poucos graus), depende de apoio firme e não substitui um inclinômetro calibrado. Não é a elevação geográfica de satélites.
- O **azimute** reflete o magnetômetro: proximidade da própria antena, do mastro, de cabos, roçadeiras/estais e de outros metais altera a leitura. A antena deve ser girada por outra pessoa ou o telefone mantido afastado enquanto se lê a referência; use o aviso de interferência na tela Bússola.
- Os azimutes calculados para estações/repetidoras são **geográficos**; para apontar com precisão use o referencial Norte geográfico com localização do observador definida.

## Segurança de leitura

A tela de apontamento e o formulário mostram o alerta:

> **Atenção:** componentes metálicos da antena, cabos de alimentação, ímãs e estruturas metálicas podem interferir no magnetômetro. Mantenha o telefone afastado dessas fontes e observe o aviso de interferência na tela Bússola.

Recomendações: afaste o telefone de ímãs, alto-falantes, cabos de energia, ferramentas e estruturas metálicas; faça a leitura antes de conectar cabos/força; prefira apoios não metálicos; calibre (movimentos em oito) longe de interferências.
