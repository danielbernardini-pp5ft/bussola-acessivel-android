# Arquitetura

## Visão geral

Aplicativo Android de módulo único Gradle (`:app`), escrito em Kotlin, com interface em Jetpack Compose (Material 3) e arquitetura **MVVM + repositórios + casos de uso puros**. As regras de cálculo (ângulos, geodesia, Maidenhead, SGP4, apontamento, versão) são objetos Kotlin puros sem dependências do Android, testáveis na JVM e reutilizados pelas telas e pelos ViewModels.

```
┌──────────────────────────── UI (Compose) ────────────────────────────┐
│ Telas (Home, Bússola, Apontamento, Radioamador, Antenas, Repetidoras,│
│ Satélites, Acessibilidade e aparência, Configurações)                │
│ Componentes acessíveis · Tema (paleta WCAG) · Haptics · Navegação    │
└───────────────▲─────────────────────────────────────▲────────────────┘
                │ StateFlow (UiState)                  │ eventos/ações
┌───────────────┴──────────── ViewModels ─────────────┴────────────────┐
│ CompassVM · PointingVM · RadioVM · StationFormVM · AntennaVM/F/Point │
│ RepeaterVM/Form · SatelliteVM/Form · AccessibilityVM · SettingsVM    │
└───────▲──────────▲─────────────▲──────────────▲──────────────▲───────┘
        │          │             │              │              │
┌───────┴───┐ ┌────┴─────┐ ┌─────┴─────┐ ┌──────┴──────┐ ┌─────┴──────┐
│ Sensores  │ │  Geo     │ │ Satélites │ │  Storage    │ │  Updates   │
│ Compass   │ │ Geodesia │ │ TLE/SGP4  │ │ Room +      │ │ GitHub API │
│ DataSource│ │ Maiden-  │ │ Passagens │ │ DataStore   │ │ Download + │
│ (Sensor   │ │ head     │ │ CelesTrak │ │ Repositórios│ │ verificação│
│ Manager)  │ │ Declina- │ │           │ │             │ │ WorkManager│
│           │ │ ção      │ │           │ │             │ │            │
└───────┬───┘ └──────────┘ └───────────┘ └─────────────┘ └────────────┘
        │
┌───────┴─────────────────── Lógica pura (JVM) ────────────────────────┐
│ core (AngleMath, PortugueseNumbers) · compass (DirectionClassifier,  │
│ AzimuthSpeech, CompassProcessor, OrientationMath, CompassTexts) ·    │
│ geo (Geodesy, Maidenhead, Declination/NorthReference) · radio        │
│ (PointingGuidance) · antenna (AntennaPointing) · satellites (Tle,    │
│ Sgp4, LookAngles, PassPredictor) · updates (AppVersion) ·            │
│ ui.theme.ThemePalette · propagation (contrato)                       │
└───────────────────────────────────────────────────────────────────────┘
```

## Decisões arquiteturais (ADRs resumidos)

### ADR-001 — Módulo único `:app` com pacotes por responsabilidade
- **Contexto:** prazo, dispositivo de referência modesto e um único mantenedor; a missão pede separação de responsabilidades, não múltiplos módulos Gradle.
- **Decisão:** um módulo Gradle com pacotes `core`, `compass`, `geo`, `sensors`, `radio`, `antenna`, `satellites`, `propagation`, `storage`, `updates`, `ui`.
- **Consequência:** builds mais simples e rápidos (R8 gera APK release de ~1,4 MB); os limites entre domínios são garantidos por revisão e testes, e podem virar módulos Gradle no futuro sem mudar os pacotes.

### ADR-002 — MVVM com ViewModels + StateFlow e injeção manual (`AppContainer`)
- ViewModels expõem `StateFlow<UiState>` (imutável) e recebem o `AppContainer` por fábrica (`containerViewModelFactory`). Sem Hilt/Koin para reduzir dependências e código gerado.
- `AppContainer` (criado em `BussolaApp`) guarda repositórios, `UpdateManager`, fonte da bússola e fábrica de propagação. Em testes instrumentados, `compassDataSource` é substituído por um fake antes de abrir a Activity.

### ADR-003 — Processamento dos sensores como fluxo reativo
- `CompassDataSource.readings(): Flow<CompassState>` (callbackFlow sobre `SensorManager`).
- `CompassProcessor` (puro) converte vetor de rotação ou acelerômetro+magnetômetro em azimute magnético e inclinação (modelo de matriz de rotação, borda superior = azimute), aplica filtro circular adaptativo, calcula estabilidade por janela de leituras, monitora magnitude do campo (interferência) e carrega o estado de precisão informado pelo Android. Veja [SENSORS.md](SENSORS.md).

### ADR-004 — Dois referenciais de norte jamais misturados
- `ReferenceResolution` (`NorthReference.resolve`) decide o referencial efetivo. Pedir norte geográfico sem localização ou sem declinação válida mantém o norte magnético e informa isso na tela. Todas as telas que exibem azimute mostram o referencial (`Norte magnético` ou `Norte geográfico`).
- Declinação via `android.hardware.GeomagneticField` (latitude, longitude, altitude, data). Convenção: positiva para Leste; `verdadeiro = magnético + declinação`.
- Os cálculos de radioamador/antenas/repetidoras são **geográficos** (azimute inicial geodesico no WGS84) e assim são rotulados; o apontamento compara o azimute atual (no referencial escolhido) com o alvo. Ver limitação em [SENSORS.md](SENSORS.md).

### ADR-005 — Geodesia própria (Vincenty) e Maidenhead
- `Geodesy.inverse` resolve Vincenty no elipsoide WGS84 com fallback esférico para casos quase antipodais; retorna distância, azimute inicial, azimute final e azimute inverso (inicial + 180° normalizado).
- `Maidenhead` suporta 4, 6 e 8 caracteres; locator→coordenadas devolve o **centro da célula**; coordenadas→locator produz a forma canônica (campo/quadrado maiúsculos, subsquadrado minúsculo, dígitos estendidos).

### ADR-006 — SGP4/SDP4 próprio portado do código de referência
- Sem dependência nativa/Java externa para órbita: `Sgp4.kt` porta o modelo de Vallado (código de referência público `sgp4unit.cpp`/Python `sgp4`), incluindo espaço profundo (ressonâncias irez 1 e 2, Sol/Lua). Validado contra `sgp4` 2.27 em Python para ISS, AO-7, AO-10 e QO-100.
- `LookAnglesCalculator` converte TEME→ECEF (GMST), calcula azimute, elevação, distância e taxa de variação da distância com observador WGS84.
- `PassPredictor` amostra elevação (20–30 s) e refina AOS/LOS por bisseção; devolve azimutes de início/máximo/fim e sentido de deslocamento.
- Modelos `Sgp4Model` têm estado interno mutável: cada cálculo cria sua própria instância (sem compartilhar entre threads).

### ADR-007 — Armazenamento local
- **Room** (`bussola.db`): `stations`, `antennas`, `repeaters`, `satellites` (TLE em cache com época, data de coleta e fonte).
- **DataStore Preferences** (`bussola_settings`): todas as preferências do usuário (tema, acessibilidade, háptica, referencial, localização do observador, estação ativa, tolerância, atualizações, OpenPropagation). `SettingsRepository` expõe `Flow<AppSettings>` e setters tipados.
- Nenhum dado sai do aparelho.

### ADR-008 — Atualizador seguro
- `GitHubReleasesClient`: API `releases/latest`, somente HTTPS/hosts do GitHub, hash SHA-256 obrigatório (de `SHA256SUMS.txt` da release ou do campo `digest` da API).
- `UpdateManager`: download por streaming com redirecionamentos validados (hosts permitidos), hash conferido, `PackageManager.getPackageArchiveInfo` para pacote/versão/minSdk/assinatura (comparada com a do app instalado). Instalação somente via `FileProvider` + `Intent.ACTION_VIEW` (instalador oficial). `UpdateWorker` apenas verifica e notifica.
- Ver [UPDATES.md](UPDATES.md).

### ADR-009 — OpenPropagation como camada independente
- `PropagationProvider` é interface isolada em `propagation/`; `OpenPropagationClient` usa apenas HTTPS/JSON padrão e só é ativado quando o usuário configura um endereço HTTPS. Nenhum outro módulo importa `propagation`. Contrato provisório:
  - `GET {base}/health` → `{ "status": "ok", "service": "...", "version": "..." }`
  - `GET {base}/stations?q={consulta}` → `[ { "callsign": "...", "locator": "...", "name": "...", "bearing_deg": 0, "distance_km": 0 } ]`
  - `GET {base}/path?from={locator}&to={locator}&band={banda}` → `{ "from_locator": "...", "to_locator": "...", "band": "...", "distance_km": 0, "azimuth_deg": 0, "mode": "...", "reliability_percent": 0 }`
- Sem serviço público conhecido no desenvolvimento, a tela de Configurações permite salvar o endereço e testar `/health`. O azimute geográfico não é confundido com direção efetiva de propagação.

### ADR-010 — Tema acessível e paleta verificável
- `ThemePalette` (Kotlin puro) define as paletas clara, escura e de alto contraste e calcula contraste WCAG 2.1. `Theme.kt` converte a paleta para `ColorScheme` do Material 3 e aplica a escala de texto do usuário **multiplicando a escala de fonte do sistema** via `LocalDensity` (`Density(density, systemFontScale × fator)`), além de `<ll>`LocalSpacing` e `LocalLargeIndicators`.
- Testes unitários verificam contraste ≥ 4,5:1 (normal) e ≥ 7:1 (alto contraste, WCAG AAA) para todos os pares texto/fundo, inclusive com cores personalizadas.
- Alto contraste ignora a cor personalizada para garantir os limites. Tema escuro clareia a cor personalizada.

### ADR-011 — Navegação Compose (`navigation-compose`)
- Rotas em `ui/AppNavigation.kt`; tela inicial `home`; argumentos opcionais para azimute/alvo do apontamento, IDs de formulários e de apontamento de antena. A notificação de atualização abre Configurações via `MainActivity.EXTRA_OPEN_UPDATES`.

### ADR-012 — Sem síntese de voz própria
- O aplicativo **não usa `TextToSpeech`**. Usa semântica do Compose, `liveRegion` (educada) e `View.announceForAccessibility` para o botão "Consultar direção/orientação/posição". O texto falado é montado por `AzimuthSpeech` com graus por extenso; a atualização periódica usa uma região "live" que só muda no intervalo escolhido, sem mover o foco. Ver [ACCESSIBILITY.md](ACCESSIBILITY.md).

## Fluxo de dados da bússola

1. `SensorManager` → `AndroidCompassDataSource` (callbackFlow, `SENSOR_DELAY_UI`).
2. `CompassProcessor.processRotationVector` ou `processAccelMag` → `ProcessedReading` (azimute magnético, inclinação, precisão, magnitude, estabilidade, interferência).
3. `CompassViewModel` combina `AppSettings` + `CompassState`: resolve referencial (`NorthReference.resolve`), aplica conversão e classifica direção (`DirectionClassifier`), monta o texto falado (`AzimuthSpeech`).
4. `CompassScreen` desenha o azimute, a direção, o referencial, os estados de calibração/estabilidade e as opções de consulta/ajuda; `Haptics` dispara vibrações conforme as transições.

## Fluxo do apontamento guiado

`PointingGuidance.evaluate(alvo, atual, tolerância, estabilidade, precisão, casas, sistema)`:
- `diff = signedDifference(alvo, atual)` em (−180, 180], positivo = horário;
- só retorna `ALIGNED` se `|diff| ≤ tolerância` **e** estabilidade `STABLE` **e** precisão ≠ `LOW/UNRELIABLE`; caso contrário `SENSOR_UNSTABLE` com mensagem que nunca afirma alinhamento;
- `TURN_CLOCKWISE`/`TURN_COUNTERCLOCKWISE` com texto `Faltam N graus no sentido horário/anti-horário.` e versão falada por extenso.

## Fluxo de apontamento de antenas

`AntennaPointing`: `azimuteDaFrente = azimuteDoTelefone + frontOffsetDeg` e `telefoneNecessário = alvo − frontOffsetDeg`. O painel mostra frente atual, frente desejada, azimute que o telefone deve indicar e a diferença; a inclinação usa `evaluateTilt(desejada, atual, tolerância)`. Ver [ANTENNAS.md](ANTENNAS.md).

## Tratamento de erros

- Sensores ausentes → `CompassState.Unavailable` com mensagem acessível e lista de sensores.
- Formulários validam campos e mostram erro por campo (`supportingText` + semântica de erro) e erro geral quando aplicável.
- Rede (CelesTrak, GitHub, OpenPropagation) → mensagens claras e continuação com dados locais.
- Instalador/atualização → todas as falhas retornam mensagem sem derrubar o aplicativo.
