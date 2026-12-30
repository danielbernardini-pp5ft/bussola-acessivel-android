# Acessibilidade

A acessibilidade faz parte da arquitetura desde o início: a interface é construída com semântica do Compose, os textos falados são montados com graus por extenso e a paleta é verificada por testes de contraste.

## Sem voz própria

- O aplicativo **não implementa TTS** e **não usa `TextToSpeech`**.
- Com TalkBack (ou outro leitor) ativo, a acessibilidade usa os mecanismos nativos do Android:
  - semântica do Compose (papéis, rótulos, estados, títulos com `heading()`),
  - `Modifier.semantics { liveRegion = LiveRegionMode.Polite }` para anúncios educados,
  - `View.announceForAccessibility(texto)` nos botões de consulta.
- Sem leitor de tela, a interface mostra tudo visualmente e oferece feedback tátil configurável. O aplicativo **não** presume cegueira pelo estado do TalkBack.

## Compatibilidade com TalkBack

- **Direção por controle de consulta:** na tela Bússola, o botão **"Consultar direção"** anuncia, por exemplo: `Direção atual: Nordeste, quarenta e cinco graus. Referencial: Norte magnético.`
- **Sem atualização de foco por leitura:** o nó central da bússola (`azimuth_display`) tem descrição textual própria (`Direção atual: Nordeste, quarenta e cinco graus…`), mas o foco nunca é movido. A cada leitura do magnetômetro apenas o texto visual e a descrição do nó mudam; o leitor não anuncia sozinho.
- **Intervalo configurável:** em *Acessibilidade e aparência → Leitor de tela*, escolha **Somente ao consultar** (padrão), **A cada 5 s**, **15 s**, **30 s** ou **60 s**. Nesse modo existe uma região "live" educada (`reader_live_region`) que só muda no intervalo escolhido, sem mover o foco.
- **Apontamento:** estado do apontamento em região "live" educada (muda apenas quando o estado muda: girar horário/anti-horário, alinhado, instável); botão **"Consultar orientação"** lê alvo, direção atual, diferença e referencial.
- **Antenas:** botão **"Consultar orientação"** lê a frente desejada, a frente atual, o azimute que o telefone deve indicar e a instrução de giro.
- **Satélites:** botão **"Consultar posição"** lê azimute, direção, elevação (acima/abaixo do horizonte), distância e deslocamento.
- **Listas com ações:** os botões de cada cartão têm nomes completos (ex.: "Editar estação PP5FT", "Apontar antena Yagi 20m"), e os dados do cartão formam um único nó (mesclado) lido em sequência.
- **Diálogos:** confirmações de exclusão, ajuda de calibração e atualização usam `AlertDialog` com título, texto e botões rotulados.
- **Formulários:** cada campo tem rótulo, texto de apoio e erro específico (`isError` + semântica de erro); os erros gerais aparecem em aviso com borda e texto ("Informe o locator Maidenhead ou a latitude e a longitude da estação.").
- **Números e unidades:** os textos visíveis usam algarismos ("Faltam 20 graus no sentido horário.", "45°"); as descrições semânticas/faladas usam graus por extenso ("Nordeste, quarenta e cinco graus.").
- **Navegação:** tela inicial com 8 itens em ordem fixa, rótulos completos e papel de botão; botão **Voltar** em todas as telas internas; ordem de foco segue a ordem visual.

## Perfil de baixa visão — "Acessibilidade e aparência"

| Controle | Opções | Efeito |
| --- | --- | --- |
| **Tema** | Seguir o sistema, Claro, Escuro | Paleta clara ou escura. |
| **Alto contraste** | ligado/desligado | Preto, branco e amarelo com contraste ≥ 7:1 (WCAG AAA). Ignora a cor personalizada. |
| **Cor de destaque** | Azul, Verde, Laranja, Roxo, Verde-azulado, Padrão do tema ou personalizada `#RRGGBB` | Cor primária; o texto sobre a cor é escolhido (preto/branco) para contraste ≥ 4,5:1. No tema escuro a cor é clareada. Formato inválido é recusado com mensagem. |
| **Tamanho do texto** | Pequeno (0,85×), Médio (1,0×), Grande (1,2×), Muito grande (1,45×) | Multiplica a escala de fonte do sistema Android (as duas se somam). Pré-visualização na própria tela. |
| **Espaçamento** | Compacto, Normal, Amplo | Ajusta a unidade base de espaçamento de todas as telas. |
| **Indicadores grandes** | ligado/desligado | Azimute em 96sp e botões com altura mínima de 72dp. |
| **Interface simplificada** | ligado/desligado | Oculta a ilustração decorativa da rosa dos ventos. |
| **Direções** | 8, 16 ou 32 | Classificação exibida/anunciada. |
| **Precisão exibida** | 0 ou 1 casa decimal | Ex.: `45°` ou `45,3°`. |
| **Leitor de tela** | Manual, 5 s, 15 s, 30 s, 60 s | Frequência da região "live". |
| **Feedback tátil** | 4 opções independentes | Veja abaixo. |

- Botões têm altura mínima de 56dp (72dp com indicadores grandes), linhas de opção e de chave têm 56dp, alvos nunca menores que 48dp (Material 3).
- Nenhuma informação depende só de cor: estados usam texto ("Direção alinhada", "Leitura instável…", "Atenção…"), bordas e rótulos.
- A rosa dos ventos é ilustrativa; a direção está sempre em texto. Números de azimute e nomes de direção são texto ampliado.
- Compatível com ampliação de tela (Magnificação) e com a escala de fonte do sistema: tudo está em `sp`/`dp` e a rolagem vertical evita cortes.

## Feedback tátil

Configurável individualmente em *Acessibilidade e aparência → Feedback tátil*:

| Modalidade | Padrão de vibração | Quando dispara |
| --- | --- | --- |
| Direção cardeal | 25 ms | Ao mudar de direção entre os 8 pontos principais (N, NE, L, SE, S, SO, O, NO) na tela Bússola. |
| Direção alinhada | 60 ms + 80 ms de pausa + 60 ms | Ao entrar no estado "Direção alinhada" (diferença ≤ tolerância, leitura estável e calibração suficiente) no apontamento. |
| Azimute desejado atingido | 140 ms | Quando, já alinhado, a diferença fica ≤ 1°. |
| Sensores instáveis | 40/60/40/60/120 ms | Quando a leitura passa a instável na tela Bússola (no máximo um alerta a cada 5 s). |

Padrões usam `VibrationEffect.createWaveform` (API 26+). Sem vibrador, não fazem nada.

## Segurança de leitura e calibração

- A tela Bússola mostra:
  - **Precisão** conforme o Android: "Calibração alta…", "Calibração média…", "Calibração baixa. Calibre a bússola…", "Calibração necessária…" ou "Precisão de calibração ainda não informada pelo sistema." — o aplicativo nunca afirma calibração sem essa indicação.
  - **Estabilidade** pela janela recente: estável, moderada, instável, verificando.
  - **Interferência** quando a magnitude do campo sai do intervalo típico terrestre (~20–70 µT), com orientação textual para afastar ímãs, metais, alto-falantes, cabos e estruturas.
  - **"Como calibrar a bússola"**: diálogo com orientações (o Android controla a recalibração; o aplicativo não pode iniciá-la por comando).
- O apontamento **nunca** declara alinhamento com leitura instável ou precisão baixa/não confiável.

## Testes de acessibilidade

- Automatizados: `AccessibilityAtfTest` (Accessibility Test Framework sobre a árvore real de acessibilidade; verifica rótulos, textos faláveis, tamanho de alvo de toque, limites clicáveis duplicados, contraste com captura de tela) em todas as telas; e verificações de semântica nos testes de fluxo (descrições, estados, erros).
- Manuais necessários: leitura real com **TalkBack** habilitado no dispositivo (o aplicativo não declara aprovação de TalkBack sem esse teste). Procedimento em [TESTING.md](TESTING.md).
- Verificação de contraste: `ThemePaletteTest` (JVM) cobre todas as paletas e cores personalizadas.
