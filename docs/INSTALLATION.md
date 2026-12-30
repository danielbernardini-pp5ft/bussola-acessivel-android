# Instalação

## 1. Pelo APK assinado (GitHub Releases)

1. Abra <https://github.com/danielbernardini-pp5ft/bussola-acessivel-android/releases> no aparelho ou no computador.
2. Baixe `bussola-acessivel-<versão>.apk` e `SHA256SUMS.txt` da mesma release.
3. Confira o SHA-256 do APK (opcional, recomendado):
   - Windows (PowerShell): `Get-FileHash .\bussola-acessivel-1.0.0.apk -Algorithm SHA256`
   - Linux/Android (Termux): `sha256sum bussola-acessivel-1.0.0.apk`
   - Compare com a linha do APK em `SHA256SUMS.txt`.
4. Toque no APK no gerenciador de arquivos e confirme a instalação (autorize "instalar aplicativos desconhecidos" para o gerenciador de arquivos quando o Android pedir).
5. Em MIUI/Xiaomi, se a instalação for bloqueada, veja a seção MIUI abaixo.

Requisitos: Android 8.0+ e sensores de bússola (vetor de rotação ou magnetômetro + acelerômetro). O aplicativo funciona offline após instalado.

## 2. Via ADB (desenvolvimento/testes)

Pré-requisitos: Android SDK `platform-tools` (adb), depuração USB ativa no aparelho.

```bash
adb devices                                   # confirme o serial e o estado "device"
adb install -r -t app-debug.apk               # debug (id br.org.bussolaacessivel.debug)
adb install -r app-release.apk                # release assinada (id br.org.bussolaacessivel)
adb shell am start -n br.org.bussolaacessivel/.MainActivity
```

- `-t` permite instalar APK de teste/debug com `testOnly`.
- Se aparecer `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`, veja MIUI abaixo.
- Para ver logs: `adb logcat -s BussolaApp:D CompassViewModel:D`.

### Testes instrumentados no dispositivo

```bash
./gradlew connectedDebugAndroidTest            # todos os testes (aparelho desbloqueado)
./gradlew connectedDebugAndroidTest \
  "-Pandroid.testInstrumentationRunnerArguments.class=br.org.bussolaacessivel.CompassFlowTest,br.org.bussolaacessivel.PointingTest"
```

Os testes instalam o APK de teste e o app debug, substituem a fonte dos sensores por uma simulada e limpam o banco/DataStore a cada teste. O **primeiro aparelho conectado** é usado; para escolher um: `ANDROID_SERIAL=<serial> ./gradlew connectedDebugAndroidTest`.

## 3. MIUI / Xiaomi (POCO F2 Pro e semelhantes)

A MIUI exige autorizações adicionais para instalação manual e via ADB:

1. **Configurações → Sobre o telefone → Versão do MIUI (7 toques)** → ativar **Opções do desenvolvedor**.
2. **Configurações → Configurações adicionais → Opções do desenvolvedor:**
   - **Depuração USB** ligada;
   - **Instalar via USB** ligada (autoriza instalações via adb);
   - **Não perturbe** se houver opção de "instalar via USB sem confirmação": deixar **desligada** se quiser a confirmação na tela (recomendado).
3. Conecte o cabo, autorize a chave RSA de depuração na tela do aparelho e aceite a instalação quando a MIUI mostrar o aviso **"Bloqueio na instalação — Instalar app …?"** (toque em **Instalar**; desbloqueie o aparelho se pedir senha/PIN).
   - O aparelho precisa estar **desbloqueado com a tela ligada** durante toda a instalação. Com o aparelho bloqueado, o ADB pode retornar `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`.
   - A notificação de bloqueio da MIUI também permite liberar instalações futuras (desmarque "bloquear" se quiser permitir).
4. Para instalar manualmente um APK baixado: **Configurações → Senhas e segurança → Privacidade → Instalar apps desconhecidos** → escolher o aplicativo (gerenciador de arquivos/navegador) e permitir. O instalador do sistema ainda pede confirmação.
5. Se o aparelho continuar bloqueado: `adb shell input keyevent KEYCODE_WAKEUP` apenas acende a tela; é necessário desbloquear (PIN/impressão digital) no próprio aparelho.

O aplicativo **não** altera configurações do aparelho, não usa root e não pede desbloqueio de bootloader.

## 4. Primeiro uso

1. Abra o **Bússola Acessível** (ícone na gaveta de aplicativos; nome exibido "Bússola Acessível").
2. Na tela inicial, escolha uma das funções ou comece pela **Bússola**: mantenha o telefone na horizontal, tela para cima, borda superior para frente e mova em forma de oito se o aplicativo indicar calibração baixa.
3. Opcional: **Configurações → Localização do observador** (latitude/longitude) para usar norte geográfico e cálculos de satélites; **Radioamador** para cadastrar sua estação; **Acessibilidade e aparência** para ajustar texto, tema, contraste e feedback tátil.
4. Permissões pedidas apenas quando necessárias: notificações (Android 13+, opcional), localização aproximada (opcional, ao tocar em "Usar localização do aparelho"), instalação de apps (somente ao instalar uma atualização).

## 5. Desinstalação

- **Configurações do Android → Aplicativos → Bússola Acessível → Desinstalar**; ou `adb uninstall br.org.bussolaacessivel` (e `br.org.bussolaacessivel.debug` para o debug).
- Todos os dados locais (cadastros e preferências) são removidos.

## 6. Solução de problemas

| Sintoma | Causa provável | Ação |
| --- | --- | --- |
| "Aplicativo não instalado" / conflito de assinatura | APK com chave diferente ou versão debug/release trocada | Desinstale a versão anterior do mesmo `applicationId` (debug e release são aplicativos separados) e instale de novo. Não há rebaixamento automático. |
| `INSTALL_FAILED_USER_RESTRICTED` | MIUI bloqueando / aparelho bloqueado | Desbloqueie o aparelho, ative "Instalar via USB" e aceite o aviso da MIUI. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Assinatura diferente da instalada | Só instale APKs assinados pela mesma chave (releases oficiais). |
| Bússola não aparece / "Sensores indisponíveis" | Aparelho sem vetor de rotação nem magnetômetro+acelerômetro | Verifique em Configurações → Sensores do aparelho. |
| Azimute errado | Calibração baixa ou interferência metálica | Afaste-se de metais/ímãs, faça movimentos em oito; veja o estado de calibração e interferência na tela Bússola. |
| "Cor personalizada não é usada…" | Alto contraste ativo | Desligue alto contraste ou aceite a cor de destaque do alto contraste. |
| Atualização recusada | Hash/assinatura/versão inválidos | Use apenas releases oficiais com `SHA256SUMS.txt`. |
