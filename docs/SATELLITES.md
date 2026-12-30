# Satélites

Rastreamento informativo de satélites com propagação **SGP4/SDP4** própria, cache local de TLEs e cálculo de passagens.

## Fonte dos TLEs

- **CelesTrak** (`https://celestrak.org/NORAD/elements/gp.php`): grupo `amateur` (satélites de radioamador) e busca por `CATNR` (número NORAD). HTTPS, sem autenticação.
- **Manual:** linha de nome + linha 1 + linha 2 do TLE (formato de 69 colunas), validados.
- O TLE fica salvo no Room com época, instante da coleta e fonte ("CelesTrak" ou "Manual").
- **Offline:** sem internet, os TLEs já salvos continuam disponíveis; a idade dos elementos é mostrada em dias/horas (aviso para mais de 7 dias). A atualização mostra erro tratado e mantém o cache.

## Validação do TLE

`TleParser`/`Tle.kt`:
- Número de catálogo NORAD consistente entre as linhas; linha 1 começando com `1 `, linha 2 com `2 `; comprimento e checksum módulo 10 de cada linha; campos numéricos obrigatórios.
- Erros retornados: "TLE inválido. Confira as linhas 1 e 2 (69 colunas cada) e tente novamente." ou específicos (checksum, NORAD).
- `Tle` preserva as linhas exatamente como recebidas.

## Propagação

`Sgp4.kt` porta o modelo de referência (Vallado) para elementos próximos (SGP4) e profundos (SDP4: 2 dias, ressonâncias de meio dia e um dia, perturbações do Sol e da Lua). Entrada: TLE + minutos desde a época. Saída: posição e velocidade TEME (km, km/s).

`LookAnglesCalculator.kt`:
- Converte TEME → ECEF com GMST (rotação sideral de Greenwich).
- Observador no elipsoide WGS84 (latitude geodésica, longitude, altitude) → posição ECEF.
- Retorna **azimute geográfico** (0–360°), **elevação** (−90°..90°), **distância** (km), **taxa de variação da distância** (km/s) e direção do deslocamento (aproximando/afastando, com elevação).
- Se o observador não tem altitude, usa 0 m.

`PassPredictor.kt`:
- Procura as próximas 24 h, elevação mínima 5°, passo de amostragem de 20 s, limitando a 20 passagens e 400 iterações.
- Refina início (AOS) e fim (LOS) por bisseção; devolve início, máximo de elevação (elevação e azimute), fim (azimute de saída), duração e se a passagem é noturna (avaliada por posição do Sol).

## Observador e referencial

- Observador = localização definida em Configurações; se ausente, usa a estação ativa (Radioamador) com localização; se nenhuma, pede para definir.
- Azimute de satélite é sempre **geográfico** (WGS84). Ao apontar (botão envia o azimute para o Apontamento guiado), o azimute do telefone segue o referencial escolhido; para coincidir, use Norte geográfico com localização definida.

## Uso na tela Satélites

1. **Adicionar satélite:** buscar por número NORAD na CelesTrak (precisa de internet) ou colar nome/linhas 1 e 2 do TLE (funciona offline).
2. **Atualizar elementos orbitais (CelesTrak):** baixa o grupo `amateur` e substitui o cache; satélites manuais permanecem.
3. Toque em um satélite da lista (selecionar) para ver:
   - **Azimute, direção, elevação, distância e deslocamento** atualizados a cada segundo;
   - **Idade dos dados** (época e coleta, com aviso acima de 7 dias) e fonte;
   - botão **Consultar posição** (leitor de tela) e **Apontar para o satélite** (abre o apontamento com o azimute calculado);
   - **Próximas passagens (24 h)**: início, máxima elevação, fim, duração, azimutes e indicação de passagem noturna.
4. Excluir com confirmação.

## Limitações

- Precisão depende da idade dos TLEs: acima de 7–14 dias a posição pode se afastar dezenas de km; o aviso é exibido.
- O rastreamento é informativo para radioamador (ponteiro de antena). Não substitui efemérides operacionais nem alertas oficiais.
- Sem internet e sem nenhum TLE salvo, a lista fica vazia e a tela orienta como adicionar.
- O modelo SGP4/SDP4 foi validado contra a biblioteca de referência `sgp4` (Python) em testes de desenvolvimento; os testes unitários `Sgp4Test` cobrem ISS, órbita profunda (AO-7/AO-10) e casos de erro.
