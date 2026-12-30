# Testes e verificação

## Estratégia

| Camada | O que cobre | Onde roda |
| --- | --- | --- |
| **Unitários (JVM)** | Lógica pura: ângulos, direções 8/16/32, fala semântica, processamento dos sensores (vetor de rotação e acelerômetro+magnetômetro simulados), estabilidade/interferência, geodesia (Vincenty), Maidenhead 4/6/8, declinação e referencial, apontamento guiado e de antenas, SGP4/SDP4, TLE, passagens, comparação de versões e contraste WCAG das paletas | `./gradlew testDebugUnitTest` (sem aparelho) |
| **Instrumentados** | Fluxos reais da interface Compose (navegação, formulários, validação, persistência Room/DataStore, apontamento, satélites, configurações, atualizador) com fonte de sensores simulada | `connectedDebugAndroidTest` / `am instrument` em aparelho físico |
| **Acessibilidade (ATF)** | Accessibility Test Framework 3.1.2 sobre a árvore real da janela (`UiAutomation`): texto falável, rótulo de imagem, contraste (com captura de tela), tamanho do alvo de toque, textos/limites clicáveis duplicados, ordem de travessia, descrição em campo editável etc. — em todas as telas | No aparelho, junto dos demais testes instrumentados |
| **Estático** | Lint Android (erros e warnings) | `./gradlew lintDebug` |
| **Builds** | `assembleDebug`, `assembleRelease` (R8), verificação de assinatura com `apksigner` | Local e CI |
| **Manual no aparelho** | Sensores reais, TalkBack real, instalação/atualização real | Ver "Roteiro manual" abaixo |

## Resultados obtidos neste desenvolvimento

Ambiente: Windows, JDK 17, Android SDK 34 / build-tools 34.0.0, Gradle 8.7.
Aparelho: **POCO F2 Pro** (codinome `lmi`, Android 12 / API 31, MIUI 14 `V14.0.1.0.SJKMIXM`, 1080×2400, densidade 440), serial `854ba217`.

### Unitários (JVM)

`./gradlew testDebugUnitTest` — **80 testes, 0 falhas**:

| Classe | Testes |
| --- | --- |
| CompassProcessorTest | 21 |
| GeoTest (geodesia, Maidenhead, declinação/referencial) | 15 |
| PointingAndVersionTest (apontamento, antenas, versão) | 17 |
| AngleMathTest | 11 |
| Sgp4Test (ISS, órbita profunda, erros) | 11 |
| ThemePaletteTest (contraste WCAG de todas as paletas) | 5 |

### Instrumentados e acessibilidade (aparelho físico)

> **Observação sobre MIUI:** nos testes instrumentados, o MIUI 14 nega o `startActivity` feito pelo processo de instrumentação quando outro app está em primeiro plano (`MIUILOG- Permission Denied Activity`), o que travava os testes. Por isso `TestSupport.MainActivityLauncher` abre a `MainActivity` pelo shell (`am start`, permitido pelo sistema) e a fecha com `finish()` na thread principal. É uma adaptação **exclusiva dos testes**; o aplicativo não usa shell. A tela precisa estar desligada? Não: o roteiro usa `svc power stayon true` durante a execução.

| Classe | Testes | Resultado |
| --- | --- | --- |
| CompassFlowTest | 6 | OK |
| PointingTest | 6 | OK |
| RadioTest | 3 | OK |
| AntennaTest | 2 | OK |
| RepeaterTest | 1 | OK |
| SatelliteTest | 2 | OK |
| AccessibilitySettingsTest | 1 | OK |
| SettingsTest | 3 | OK |
| RoomCrudTest | 4 | OK |
| AccessibilityAtfTest | 9 | OK |
| **Total** | **37** | **OK (37/37, 0 falhas, 0 ignorados)** |

- `./gradlew connectedDebugAndroidTest` (suíte completa pelo Gradle): **BUILD SUCCESSFUL**, "Finished 37 tests on POCO F2 Pro - 12", 0 falhas, 0 ignorados (1 min 29 s).
- `AccessibilityAtfTest`: 9 telas sem erros do ATF (o teste falha se qualquer verificação retornar ERROR; os avisos são registrados no logcat com a tag `AtfTest`).
- `./gradlew lintDebug`: **0 erros, 0 warnings** (1 informação de estilo: `AutoboxingStateCreation` em `CompassScreen.kt:97`).
- Builds finais: `assembleDebug` e `assembleRelease` com sucesso.
  - `app-debug.apk`: 10.768.168 bytes, SHA-256 `0094df4dc62f19628297ce9a45e3a443ade067c28d356a95da9caa75367bb155`.
  - `app-release.apk`: 1.442.314 bytes, SHA-256 `a29ba1757920a3325a13355a43b9e49123ed4f89da803e083bbe59bca5462c2e`; `apksigner verify`: verifica, esquema v2, certificado `CN=Bussola Acessivel, OU=Release, O=PP5FT, L=Sao Paulo, ST=SP, C=BR`, SHA-256 `49c3b25fb51191c8702a13396d0a0120b21ba6e5075b036edffe5319e19670c5`.

### Verificação manual no aparelho (release 1.0.0 instalada)

- APK release assinado instalado via `adb install -r` (com a confirmação do diálogo MIUI "Instalar via USB" aceita no aparelho).
- `dumpsys sensorservice` confirma no POCO F2 Pro: **Rotation Vector** (qualcomm), **ak0991x Magnetometer** (akm), **lsm6dso Accelerometer** e **lsm6dso Gyroscope** (STMicro), além de geomagnetic rotation vector, game rotation vector e sensores não calibrados.
- App aberto (`br.org.bussolaacessivel/.MainActivity` em primeiro plano, sem falhas no logcat); `UpdateWorker` executou e retornou `SUCCESS`.
- Tela Bússola com **leitura real do sensor** (sem fonte simulada): mostrou `101° — Leste`, referencial `Norte magnético`, `Precisão: Calibração alta. Precisão boa.`, `Estabilidade: Leitura instável. Mantenha o aparelho firme e afaste-o de objetos metálicos.` e o aviso `Possível interferência magnética detectada...` — comportamento esperado com o aparelho na mão; comprova a leitura do magnetômetro/vetor de rotação real e os estados de qualidade/interferência.
- **Atualizador no aparelho (release 1.0.0):** Configurações → Atualizações mostrou `Versão instalada 1.0.0`, `Última verificação 30/12 às 15:19` (feita pelo `UpdateWorker` ao abrir) e, ao acionar **Verificar atualizações agora**, `Última verificação` passou para `30/12 às 16:00` — a consulta manual ao GitHub Releases foi executada. O texto de status exibido abaixo do botão não foi capturado na leitura de tela (ficou fora da área visível durante a navegação com TalkBack) e o **download + instalação de uma atualização não foi comprovado end-to-end**, porque a única release publicada (v1.0.0) tem a mesma versão instalada; para testar esse fluxo é necessário publicar uma versão maior (ex.: v1.0.1) e repetir no aparelho.
- **Sensores do aparelho (tela Configurações → Sensores do aparelho):** `Vetor de rotação: disponível`, `Magnetômetro: disponível`, `Acelerômetro: disponível`, `Giroscópio: disponível`, `Sensor de orientação (antigo): disponível`, `Vetor de rotação do jogo (sem magnetômetro): disponível`; `Fonte usada para a bússola: Vetor de rotação (fusão do Android), conferido com o magnetômetro.`
- **APK da release publicado:** baixado do GitHub (`evidence/gh_release/`): `bussola-acessivel-1.0.0.apk` (1.442.323 bytes) com SHA-256 `8e38411facde4beaa129f30e668fac7817e6aafd51cabb6971f1d2faccb0b941`, idêntico ao `SHA256SUMS.txt` da release; `apksigner verify` confirma esquema v2 e certificado `CN=Bussola Acessivel, OU=Release, O=PP5FT, L=Sao Paulo, ST=SP, C=BR` (SHA-256 `49c3b25fb51191c8702a13396d0a0120b21ba6e5075b036edffe5319e19670c5`).
- **Não verificado nesta execução:** leitura completa com TalkBack em todas as telas (apenas confirmação de que o TalkBack estava ativo no aparelho); alternância real de direção girando o aparelho; instalação de atualização a partir de uma release mais nova; atualização de TLE online via CelesTrak; CelesTrak/OpenPropagation com rede; comportamento em Android 13/14 (permissão de notificações).

### Roteiro manual no aparelho

Verificações que dependem do hardware ou de um leitor de tela real (não simuláveis de forma confiável):

1. **Sensores reais:** `adb shell dumpsys sensorservice | grep -i -E "magnet|rotation|accel|gyro"` para confirmar os sensores; abrir a tela Bússola com o aparelho real e comparar a direção com uma bússola física; verificar estados de calibração/estabilidade/interferência; agitar o aparelho e confirmar "Leitura instável"; aproximar um ímã e confirmar o aviso de interferência.
2. **TalkBack real:** ativar TalkBack, abrir cada tela e confirmar: leitura de títulos, botões, valores, erros; botão "Consultar direção/orientação/posição" falando; região "live" respeitando o intervalo configurado (5/15/30/60 s) sem mover o foco; foco nunca preso; toda ação alcançável por toque exploratório.
3. **Aparência:** alternar cada opção e confirmar visualmente (tema, alto contraste, cor personalizada, tamanhos, espaçamento, indicadores grandes, interface simplificada, direções, casas decimais).
4. **Háptica:** com feedback tátil ligado, confirmar vibração ao cruzar direções cardeais, ao alinhar e ao atingir o alvo; desligar cada opção e confirmar.
5. **Persistência:** cadastrar estação/antena/repetidora, fechar pelo recentes e reabrir; confirmar dados.
6. **Atualizador:** com uma release publicada, verificar atualização, baixar, tentar instalar e confirmar as telas do instalador; testar hash inválido (recusa); testar "Ignorar esta versão"/"Lembrar depois".
7. **Satélites reais:** atualizar elementos da CelesTrak via Wi-Fi (com internet), acompanhar ISS; desligar a rede e confirmar que o cache continua com a idade indicada; conferir passagens com fonte externa (ex.: Heavens-Above) com margem de minutos.
8. **Permissões:** instalar atualização pedindo "Instalar apps desconhecidos"; "Usar localização do aparelho" pedindo localização aproximada; notificações no Android 13+.

Resultados desta execução manual estão no relatório final entregue ao solicitante (o que foi e o que não foi possível comprovar).

## Como executar

```bash
# 1. Unitários (sem aparelho)
./gradlew testDebugUnitTest

# 2. Lint
./gradlew lintDebug
# relatório: app/build/reports/lint-results-debug.txt (e .html)

# 3. Instrumentados pelo Gradle (o aparelho precisa estar desbloqueado e com a tela ligada)
./gradlew connectedDebugAndroidTest

# 4. Ou diretamente por adb (uma classe por vez; controle fino de logs)
adb shell svc power stayon true
adb shell am instrument -w -e class br.org.bussolaacessivel.CompassFlowTest \
  br.org.bussolaacessivel.debug.test/androidx.test.runner.AndroidJUnitRunner
# Windows/Git Bash: scripts/run_device_tests.sh [serial] [Classes...]
```

- Os testes instrumentados instalam `app-debug.apk` e `app-debug-androidTest.apk` (package do teste: `br.org.bussolaacessivel.debug.test`).
- Cada teste limpa o Room (`clearAllTables`) e o DataStore (`clearAllForTests`) antes de começar e substitui `container.compassDataSource` por `FakeCompassDataSource` (leituras controladas: azimute, precisão, estabilidade, inclinação, interferência).
- O `connectedDebugAndroidTest` pode desinstalar os APKs ao final no MIUI; para rodar classes separadamente com `am instrument`, instale antes:
  `adb install -r -t app/build/outputs/apk/debug/app-debug.apk` e `adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`.

## Conteúdo dos testes

### Unitários (`app/src/test/...`)

- **AngleMathTest**: normalização, diferença assinada, formatação de azimute e ângulo (0/1/2 casas, vírgula), arredondamento, `359,96°` → `0°`.
- **CompassProcessorTest**: vetor de rotação (borda superior → azimute; matriz identidade = 0°), inclinação, precisão do sensor, acelerômetro+magnetômetro, descarte de dados inválidos/NaN/antigos, filtro circular, estabilidade (STABLE/MODERATE/UNSTABLE), interferência magnética, classificação 8/16/32, fala semântica.
- **GeoTest**: Vincenty (São Paulo–Rio, linha do equador, distância zero, quase antípoda), azimute inverso, Maidenhead (normalização, 4/6/8, inválidos, ida e volta, centro da célula), declinação e `NorthReference` (magnético, geográfico com localização, fallback para magnético sem localização).
- **PointingAndVersionTest**: `PointingGuidance` (alinhado, horário, anti-horário, tolerâncias 3/5/10/15, nunca alinhado com instabilidade ou precisão baixa, graus por extenso), `AntennaPointing` (offset 0/180/90/270, frente, telefone necessário, inclinação), `AppVersion.parse/compare` (v1.2.3, pré-lançamento, inválidos).
- **Sgp4Test**: ISS e órbita profunda (AO-7, AO-10) contra valores de referência da biblioteca `sgp4` (Python); validação de TLE/checksum; passagens.
- **ThemePaletteTest**: contraste WCAG ≥ 4,5:1 nas paletas clara/escura e ≥ 7:1 no alto contraste, todas as combinações, cores personalizadas válidas/inválidas.

### Instrumentados (`app/src/androidTest/...`)

- **CompassFlowTest** (6): tela inicial com os 8 módulos e navegação com Voltar; bússola com azimute/direção/referencial/calibração/estabilidade e atualização a cada leitura; sensores indisponíveis com mensagem acessível; norte geográfico exige localização (declinação) e cai para magnético sem localização; região "live" respeita o intervalo configurado (5 s); sistema de direções (8) e casas decimais (1).
- **PointingTest** (6): apontamento guiado (girar horário/anti-horário), alinhamento com tolerância, leitura instável nunca alinha, tolerância alterada na tela, botão "Consultar orientação", persistência da tolerância.
- **RadioTest** (3): cadastro com validações (indicativo, locator/coordenadas, locator inválido, minúsculas → canônico), definir ativa, cálculo (azimute inicial/inverso, distância, locator), apontamento, edição, exclusão e estado vazio; locator derivado das coordenadas; persistência após fechar/reabrir.
- **AntennaTest** (2): CRUD com tipo personalizado obrigatório, offset de frente 180°, ganho/azimute de referência, apontamento com frente = telefone + offset (270°+180°=90°), mudança de alvo (100° → faltam 10° horário; telefone 280°), inclinação (aumentar 15°), edição e exclusão; validação de frequência/ganho/inclinação inválidos e offset personalizado (45°).
- **RepeaterTest** (1): validações, offset automático (+0,4 MHz), subtom, locator, azimute/distância/inverso, apontamento, exclusão.
- **SatelliteTest** (2): TLE fixo da ISS em cache com observador definido — idade/fonte, azimute/elevação/distância/deslocamento em tempo real, passagens, apontamento para o satélite; validação de TLE manual (vazio, checksum inválido) e NORAD inválido.
- **AccessibilitySettingsTest** (1): tema escuro, alto contraste, texto muito grande, espaçamento amplo, indicadores grandes, interface simplificada, leitor 30 s, háptica (liga alvo, desliga cardeal), cor personalizada inválida e válida; persistência após reabrir.
- **SettingsTest** (3): localização do observador (inválida/válida/salva/limpa), referencial geográfico com declinação, tolerância; OpenPropagation (URL inválida, vazio, HTTPS salvo, teste com porta fechada); atualização (versão instalada, verificação automática, intervalo 6 h, verificação manual tolerando rede ausente).
- **RoomCrudTest** (4): CRUD de estação, antena, repetidora, upsert/remoção de satélite, ida e volta de configurações.
- **AccessibilityAtfTest** (9): ATF em Início, Bússola, Apontamento, Radioamador, Antenas, Repetidoras, Satélites, Acessibilidade e aparência, Configurações.

## Tratamento de falhas e limitações dos testes

- Os testes instrumentados usam uma fonte simulada de sensores; não provam o funcionamento do magnetômetro real (coberto no roteiro manual).
- O ATF verifica regras automáticas de acessibilidade; não substitui o teste com TalkBack real.
- A verificação manual de atualização no SettingsTest não depende de rede: aceita "Sem atualizações", "Não foi possível verificar" ou "Atualização disponível" e falha apenas se travar/derrubar o app.
- O teste de OpenPropagation usa `127.0.0.1:9` (porta fechada) para validar a falha tratada sem depender de serviço externo.
- Sem internet no aparelho, `SatelliteTest` usa apenas o TLE local; `refreshAmateurGroup` não é exercitado no aparelho.
- A execução local no MIUI precisa da tela ligada/desbloqueada e pode exigir `adb shell svc power stayon true` (a tela apaga em 60 s por padrão). O bloqueio de background start do MIUI é contornado pelo helper descrito acima.
