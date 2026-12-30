# Histórico de versões

Formato baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/). Versionamento semântico.

## [1.0.0] — 2026-12-30

Primeira versão estável.

### Adicionado

- **Bússola** com azimute de 0° a 359,9° da borda superior do telefone, classificação em 8, 16 e 32 direções, referencial norte magnético ou norte geográfico (declinação magnética via `GeomagneticField`), precisão de 0 ou 1 casa decimal, estado de calibração e de estabilidade, aviso de interferência magnética e rosa dos ventos ilustrativa opcional.
- **Apontamento guiado** com azimute desejado, diferença angular, instruções "faltam X graus no sentido horário/anti-horário", tolerância configurável (3°, 5°, 10°, 15°) e regra de segurança que impede declarar alinhamento com leitura instável ou calibração insuficiente.
- **Modo Radioamador** com cadastro local de estações, locator Maidenhead de 4, 6 e 8 caracteres, cálculo de azimute inicial, azimute inverso, direção e distância geodésica (Vincenty, WGS84) e envio ao apontamento guiado.
- **Antenas**: cadastro (Yagi, quadra cúbica, dipolo, vertical, log-periódica, loop, outras), orientação da frente em relação à marca de referência (0°, 180°, 90°, 270° ou valor personalizado), apontamento com conversão para o azimute do telefone, orientação de inclinação e alertas de interferência metálica.
- **Repetidoras**: cadastro com offset automático (saída − entrada), subtom, localização/locator; azimute, azimute inverso e distância; apontamento guiado.
- **Satélites**: TLE da CelesTrak (grupo `amateur`) e manual, parser/validador com checksum, propagador SGP4/SDP4 próprio, azimute, elevação, distância, direção de deslocamento, próximas passagens (24 h, elevação mínima 5°), idade dos elementos e aviso para mais de 7 dias; cache offline.
- **OpenPropagation**: camada independente, desativada por padrão, com endereço HTTPS configurável e contrato provisório documentado.
- **Acessibilidade e aparência**: tema sistema/claro/escuro, alto contraste (WCAG AAA), cor de destaque personalizável, tamanho de texto pequeno/médio/grande/muito grande combinado com a escala do sistema, espaçamento compacto/normal/amplo, indicadores grandes, interface simplificada, intervalo de atualização para o leitor de tela (manual, 5, 15, 30 ou 60 s) sem mover o foco, e feedback tátil independente para direção cardeal, alinhamento, alvo (≤ 1°) e sensores instáveis.
- **Configurações**: referencial de azimute, localização do observador (manual ou aproximada do aparelho, com permissão), tolerância, atualizações, OpenPropagation e diagnóstico dos sensores.
- **Atualizador** via GitHub Releases: verificação manual e periódica (WorkManager, intervalo configurável), novidades, download HTTPS, verificação SHA-256 obrigatória, validação de pacote/versão/minSdk/assinatura digital e instalação pelo instalador oficial do Android.
- **Testes**: unitários (JVM) para sensores simulados, ângulos, geodesia, Maidenhead, declinação/referencial, SGP4/SDP4, apontamento, versão e contraste de paletas; instrumentados no dispositivo para fluxos, persistência, configurações e acessibilidade (ATF).
- **CI/CD**: workflows do GitHub Actions para CI (testes, lint, build debug e release) e publicação de releases assinadas com `SHA256SUMS.txt`.
- **Documentação** em `docs/` e assinatura de release estável fora do repositório.
