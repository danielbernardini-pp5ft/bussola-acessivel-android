# Bússola Acessível

Aplicativo Android inclusivo de bússola eletrônica, apontamento guiado e ferramentas para radioamadores. Funciona com os sensores internos do telefone, sem voz própria (usa o leitor de tela ativo, como o TalkBack), com interface adaptável para baixa visão e feedback tátil configurável.

- **Aplicativo:** `br.org.bussolaacessivel` (debug: `br.org.bussolaacessivel.debug`)
- **Versão:** 1.0.0 (versionCode 1)
- **Android mínimo:** 8.0 (API 26) · **Alvo:** Android 14 (API 34)
- **Dispositivo de referência:** Xiaomi POCO F2 Pro (codinome `lmi`, Android 12 / MIUI 14)
- **Linguagem/UI:** Kotlin, Jetpack Compose (Material 3), MVVM, Room, DataStore, WorkManager, Coroutines/Flow

## Funcionalidades

| Módulo | O que faz |
| --- | --- |
| **Bússola** | Azimute de 0° a 359,9° da borda superior do telefone na horizontal, direção em 8/16/32 pontos, referencial magnético ou geográfico (declinação por `GeomagneticField`), estado de calibração e estabilidade, aviso de interferência, rosa dos ventos ilustrativa (opcional). |
| **Apontamento** | Apontamento guiado com azimute desejado, diferença angular, instrução "faltam X graus no sentido horário/anti-horário", alinhamento com tolerância de 3°, 5°, 10° ou 15°. Nunca declara alinhamento com leitura instável ou calibração insuficiente. |
| **Radioamador** | Cadastro local de estações (indicativo, nome, locator Maidenhead de 4/6/8 caracteres, latitude, longitude, altitude, observações), cálculo de azimute inicial, azimute inverso, direção e distância geodésica (WGS84) e envio direto ao apontamento guiado. |
| **Antenas** | Cadastro de antenas (tipo, banda, frequência, ganho, polarização, altura, azimute de referência, orientação da frente em relação à marca de referência, inclinação desejada) e apontamento que converte o azimute do telefone no azimute da frente, com orientação de inclinação e alertas de interferência metálica. |
| **Repetidoras** | Cadastro com offset calculado automaticamente (saída − entrada), subtom, localização/locator; azimute, azimute inverso e distância calculados a partir da origem configurada; apontamento guiado. |
| **Satélites** | Elementos orbitais (TLE) da CelesTrak ou digitados manualmente, propagação SGP4/SDP4 própria, azimute, elevação, distância, direção de deslocamento e próximas passagens (24 h). Offline usa o último cache e mostra a idade dos elementos. |
| **OpenPropagation** | Camada de integração independente e opcional (desativada por padrão); contrato provisório documentado em [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). |
| **Acessibilidade e aparência** | Texto pequeno/médio/grande/muito grande, tema claro/escuro/sistema, alto contraste, cor de destaque personalizável, indicadores grandes, espaçamento ajustável, interface simplificada, intervalo de atualização para o leitor de tela e feedback tátil por modalidade. |
| **Configurações** | Referencial de azimute, localização do observador (manual ou aproximada do aparelho), tolerância, atualizações, OpenPropagation e diagnóstico dos sensores. |
| **Atualizações** | Consulta ao GitHub Releases (API oficial, HTTPS), download verificado por SHA-256 e assinatura digital, instalação pelo instalador oficial do Android com confirmação do usuário. Sem root e sem instalação silenciosa. |

Detalhes em [docs/](docs/): [Arquitetura](docs/ARCHITECTURE.md) · [Acessibilidade](docs/ACCESSIBILITY.md) · [Sensores](docs/SENSORS.md) · [Radioamador](docs/RADIOAMATEUR.md) · [Antenas](docs/ANTENNAS.md) · [Satélites](docs/SATELLITES.md) · [Atualizações](docs/UPDATES.md) · [Testes](docs/TESTING.md) · [Instalação](docs/INSTALLATION.md) · [Publicação](docs/RELEASE.md).

## Requisitos

- **Aparelho:** Android 8.0 (API 26) ou superior.
- **Sensores:** vetor de rotação (`TYPE_ROTATION_VECTOR`) **ou** magnetômetro + acelerômetro. Giroscópio é opcional. Sem sensores necessários, o aplicativo informa a limitação de forma acessível.
- **Internet (opcional):** apenas para atualizações (GitHub), TLEs (CelesTrak) e OpenPropagation (se configurado). Bússola, radioamador, antenas e repetidoras funcionam offline.
- **Permissões:** internet/rede, vibração, notificações (Android 13+), instalação de pacotes (atualizador) e localização aproximada **opcional** (apenas quando o usuário toca em "Usar localização do aparelho").

## Instalação

1. **GitHub Releases (recomendado):** baixe o APK assinado da versão mais recente em <https://github.com/danielbernardini-pp5ft/bussola-acessivel-android/releases>, confira o SHA-256 publicado em `SHA256SUMS.txt` e instale pelo gerenciador de arquivos (autorize "instalar aplicativos desconhecidos" para o app de arquivos, se pedido).
2. **Via ADB:** veja [docs/INSTALLATION.md](docs/INSTALLATION.md) (inclui o procedimento para MIUI, que exige "Instalar via USB" e confirmação na tela).

Os dados ficam apenas no aparelho. Atualizações pelo próprio aplicativo preservam os dados.

## Compilação

Pré-requisitos: JDK 17, Android SDK (platform 34, build-tools 34.0.0). O Gradle Wrapper 8.7 está incluído.

```bash
# Windows (Git Bash)
export JAVA_HOME="C:/Program Files/Java/jdk-17"
./gradlew assembleDebug        # APK debug: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # testes unitários (JVM)
./gradlew lintDebug            # análise estática
./gradlew assembleRelease      # APK release (assinado se keystore.properties existir)
```

A assinatura de release é lida de `keystore.properties` (fora do Git) ou das variáveis `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. **Nunca versione keystore ou senhas.** Veja [docs/RELEASE.md](docs/RELEASE.md).

## Estrutura do projeto

```
bussola-acessivel-android/
├── app/src/main/java/br/org/bussolaacessivel/
│   ├── core/            utilitários angulares e números por extenso
│   ├── compass/         classificação de direções, fala semântica, processamento (fusão, filtro, estabilidade)
│   ├── geo/             geodesia (Vincenty), Maidenhead, declinação, referencial magnético/geográfico
│   ├── sensors/         fonte de dados da bússola (SensorManager) e abstração para testes
│   ├── radio/           apontamento guiado (puro)
│   ├── antenna/         apontamento de antenas e inclinação (puro)
│   ├── satellites/      parser/validação TLE, SGP4/SDP4, ângulos de observação, passagens, CelesTrak, repositório
│   ├── propagation/     camada independente OpenPropagation
│   ├── storage/         entidades Room, DAOs, repositórios, DataStore de configurações
│   ├── updates/         versão, cliente GitHub Releases, gerenciador (download/verificação/instalação), Worker
│   └── ui/              tema, componentes, telas Compose, ViewModels, navegação, feedback tátil
├── app/src/test/        testes unitários (JVM)
├── app/src/androidTest/ testes instrumentados, acessibilidade (ATF) e persistência
├── docs/                documentação técnica e de uso
├── .github/workflows/   CI e publicação de releases
├── CHANGELOG.md · CONTRIBUTING.md · LICENSE
```

## Privacidade e segurança

- Sem anúncios, sem telemetria, sem contas.
- Dados de estações, antenas, repetidoras, satélites e configurações ficam no aparelho (Room/DataStore); backup do Android pode incluí-los conforme [backup_rules.xml](app/src/main/res/xml/backup_rules.xml).
- Conexões de rede são somente HTTPS: API do GitHub, CelesTrak e o serviço OpenPropagation que o usuário configurar.
- O atualizador só aceita APK de host do GitHub com SHA-256 obrigatório, pacote, versão maior, `minSdk` compatível e **mesma assinatura digital** do aplicativo instalado.

## Limitações conhecidas

- A precisão da bússola depende do magnetômetro do aparelho, da calibração feita pelo Android e da ausência de interferências magnéticas (metais, ímãs, alto-falantes, cabos, estruturas).
- A inclinação usa o vetor de gravidade/rotação do telefone: tem precisão de poucos graus e não substitui instrumento de medição calibrado. Não é elevação geográfica de satélites.
- Satélites: precisão depende da idade dos TLEs; elementos com mais de 7 dias geram aviso. O rastreamento é informativo e não substitui efemérides operacionais.
- OpenPropagation não possui serviço público com endereço e contrato estáveis conhecidos; a integração é opcional e o contrato é provisório.
- A instalação de atualizações depende do instalador oficial do Android e da confirmação do usuário (e, em MIUI, de "Instalar via USB"/permissão de fontes desconhecidas).

## Licença

MIT — veja [LICENSE](LICENSE).
