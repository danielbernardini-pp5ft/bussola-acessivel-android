# Como contribuir

Obrigado pelo interesse no Bússola Acessível.

## Princípios do projeto

1. **Acessibilidade primeiro.** Toda tela ou mudança deve funcionar com TalkBack (ou outro leitor de tela), com baixa visão e sem leitor de tela. Não adicione TTS próprio: use os mecanismos nativos de acessibilidade.
2. **Honestidade.** Nunca declare alinhamento, calibração ou precisão sem evidência dos sensores. Nunca invente dados orbitais ou coordenadas.
3. **Privacidade.** Sem telemetria, sem anúncios. Rede apenas HTTPS e somente para atualizações, TLEs e OpenPropagation (opcional).
4. **Offline primeiro** para bússola, radioamador, antenas e repetidoras.
5. **Código puro testável.** Cálculos ficam fora de Activities/Composables (pacotes `core`, `compass`, `geo`, `radio`, `antenna`, `satellites`).

## Antes de enviar uma alteração

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Se houver dispositivo compatível conectado:

```bash
./gradlew connectedDebugAndroidTest
```

- Corrija todos os erros de lint e testes antes de abrir um Pull Request.
- Descreva o que foi testado e o que não foi possível testar.
- Para novas funcionalidades, adicione testes unitários (lógica pura) e/ou instrumentados (interface/persistência).
- Não faça commit de `keystore.properties`, `.jks`, `local.properties`, builds ou evidências locais (`evidence/`).

## Estilo

- Kotlin oficial (`4 espaços`, sem ponto e vírgula desnecessário), nomes de código em inglês e textos visíveis/descritivos em português do Brasil.
- Textos visíveis com algarismos ("Faltam 20 graus no sentido horário."); descrições semânticas/faladas com graus por extenso ("Nordeste, quarenta e cinco graus.").
- Componentes interativos devem ser `Button`/`OutlinedButton`/`Checkbox`/`Switch`/`RadioButton` com rótulo, ou `Row` com `toggleable(role = Role.Switch)` / `selectable(role = Role.RadioButton)`.
- Não dependa apenas de cor: use texto e formas.

## Segurança

- Não abra issues públicas com dados sensíveis.
- Vulnerabilidades: contate o mantenedor em particular (perfil no GitHub).

## Licença

Ao contribuir, você concorda em licenciar sua contribuição sob a Licença MIT (veja `LICENSE`).
