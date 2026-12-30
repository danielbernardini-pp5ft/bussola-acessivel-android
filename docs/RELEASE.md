# Publicação e assinatura

## Chave de assinatura

A chave de release é **estável** e fica **fora do repositório**. O atualizador só aceita APKs assinados por esta chave (comparação da assinatura digital), então guarde-a com backup seguro.

Local usada neste desenvolvimento (fora do projeto):
- `C:\Users\Daniel\AndroidDev\keys\bussola-acessivel-release.jks` — PKCS12/RSA 4096, validade 10000 dias, alias `bussola-release`, DN `CN=Bussola Acessivel, OU=Release, O=PP5FT, L=Sao Paulo, ST=SP, C=BR`.
- `C:\Users\Daniel\AndroidDev\keys\release-password.txt` — senha do keystore/chave (mesma).
- `bussola-acessivel-android/keystore.properties` (ignorado pelo Git) aponta para esses arquivos.

Certificado (SHA-256): `49c3b25fb51191c8702a13396d0a0120b21ba6e5075b036edffe5319e19670c5`.

**Nunca** faça commit de `.jks`, `keystore.properties`, `release-password.txt` ou segredos. Se a chave vazar, troque-a e publique uma versão nova; os usuários precisarão reinstalar manualmente uma vez.

O Gradle lê a assinatura de:
1. `keystore.properties` na raiz do projeto (preferencial em desenvolvimento):
   ```properties
   storeFile=C:/caminho/bussola-acessivel-release.jks
   storePassword=...
   keyAlias=bussola-release
   keyPassword=...
   ```
2. Variáveis de ambiente (usadas no CI): `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

Sem nenhuma das duas, `assembleRelease` gera APK não assinado (não publicável e não aceito pelo atualizador).

## CI (`.github/workflows/ci.yml`)

Dispara em `push`/`pull_request` para `main` e manualmente. Passos: JDK 17, Android SDK 34, testes unitários (`testDebugUnitTest`), lint (`lintDebug`), build debug e release não assinado; publica relatórios e APKs como artefatos por 14 dias.

Os testes instrumentados (`connectedDebugAndroidTest`) **não** rodam no CI: incluem ATF sobre a árvore real da janela e são executados em aparelho físico (veja `docs/TESTING.md`).

## Release (`.github/workflows/release.yml`)

Dispara com o envio de tag `v*` (ex.: `v1.0.0`). Dois trabalhos:

1. **`build-and-verify`**
   - reconstrói a keystore a partir do segredo `SIGNING_KEYSTORE_BASE64`;
   - roda `testDebugUnitTest`, `lintDebug`, `assembleRelease` (falha se qualquer um falhar — nenhuma release é publicada);
   - copia o APK para `dist/bussola-acessivel-<versão>.apk` e gera `dist/SHA256SUMS.txt`;
   - verifica a assinatura com `apksigner verify --verbose --print-certs` (falha se não verificar).
2. **`publish`** (somente se o primeiro passar)
   - cria a release `v<versão>` com o APK e `SHA256SUMS.txt`;
   - as notas vêm da seção `## [<versão>]` do `CHANGELOG.md` (ou notas automáticas, se ausente).

### Segredos necessários no GitHub

Em *Settings → Secrets and variables → Actions* do repositório:

| Segredo | Conteúdo |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0` (Linux) ou `[Convert]::ToBase64String([IO.File]::ReadAllBytes("...jks"))` (PowerShell) do arquivo `.jks`. |
| `SIGNING_STORE_PASSWORD` | Senha do keystore. |
| `SIGNING_KEY_ALIAS` | `bussola-release`. |
| `SIGNING_KEY_PASSWORD` | Senha da chave (a mesma do keystore). |

Exemplo (Git Bash, uma linha):
```bash
base64 -w0 /c/Users/Daniel/AndroidDev/keys/bussola-acessivel-release.jks | gh secret set SIGNING_KEYSTORE_BASE64 -R danielbernardini-pp5ft/bussola-acessivel-android
gh secret set SIGNING_STORE_PASSWORD -R danielbernardini-pp5ft/bussola-acessivel-android < /c/Users/Daniel/AndroidDev/keys/release-password.txt
echo -n "bussola-release" | gh secret set SIGNING_KEY_ALIAS -R danielbernardini-pp5ft/bussola-acessivel-android
gh secret set SIGNING_KEY_PASSWORD -R danielbernardini-pp5ft/bussola-acessivel-android < /c/Users/Daniel/AndroidDev/keys/release-password.txt
```
O GitHub mascara os valores nos logs; nunca cole senhas em issues, commits ou mensagens.

## Procedimento de publicação de uma versão (manual local)

1. Atualize `versionCode`/`versionName` em `app/build.gradle.kts` e adicione a seção no `CHANGELOG.md`.
2. Rode os testes e gere o APK:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleRelease
   ```
3. Confira a assinatura:
   ```bash
   "$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
   ```
4. Gere o hash:
   ```bash
   sha256sum app/build/outputs/apk/release/app-release.apk
   ```
5. Crie o commit, a tag e envie:
   ```bash
   git add -A && git commit -m "release: v1.0.0"
   git tag -a v1.0.0 -m "Bússola Acessível v1.0.0"
   git push origin main --tags
   ```
   O workflow `Release` publica o APK e o `SHA256SUMS.txt`.
6. Instale o APK no aparelho e teste a atualização a partir da versão anterior. **Não rebaixe** versões; o atualizador só aceita versão maior e mesma assinatura.

Alternativa local (se o workflow não for usado): `gh release create v1.0.0 dist/bussola-acessivel-1.0.0.apk dist/SHA256SUMS.txt --title "Bússola Acessível 1.0.0" --notes-file release-notes.md`.

## Estado da publicação (30/12/2026)

- Repositório público: <https://github.com/danielbernardini-pp5ft/bussola-acessivel-android> (main com commits `acba7c9` → `f53bfad`; tag `v1.0.0`).
- Segredos configurados: `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` (`bussola-release`), `SIGNING_KEY_PASSWORD`.
- Nenhum `.jks`, senha, `keystore.properties`, `local.properties` ou `evidence/` no histórico (verificado com `git log --all --stat` e `git ls-files`).
- Workflow `Release` (run 52816903432, tag `v1.0.0`): **sucesso** — testes unitários, lint, APK release assinado, `apksigner verify` e publicação.
- Release `v1.0.0`: <https://github.com/danielbernardini-pp5ft/bussola-acessivel-android/releases/tag/v1.0.0> com `bussola-acessivel-1.0.0.apk` (1.442.323 bytes; SHA-256 `8e38411facde4beaa129f30e668fac7817e6aafd51cabb6971f1d2faccb0b941`) e `SHA256SUMS.txt` (hash confere com o APK baixado). O APK do CI verifica com `apksigner` (esquema v2) e usa o mesmo certificado `49c3b25fb51191c8702a13396d0a0120b21ba6e5075b036edffe5319e19670c5`.
- O CI (`.github/workflows/ci.yml`) usa o Android SDK pré-instalado no runner `ubuntu-latest` (localiza o `sdkmanager` em `cmdline-tools/*/bin`), porque `android-actions/setup-android@v3` falhava ao tentar instalar o pacote `tools` (descontinuado).
- O APK gerado pelo CI difere em bytes do gerado localmente (1.442.323 × 1.442.314 bytes), por isso o SHA-256 publicado é o do artefato do CI; o atualizador lê o hash de `SHA256SUMS.txt` da própria release.

### Observações de manutenção

- Se a tag precisar ser recriada (por exemplo, após corrigir o workflow), mova-a (`git tag -f -a v1.0.0 -m ...` e `git push -f origin v1.0.0`) e confirme que o novo run do workflow `Release` venceu.
- Não reutilize a mesma tag para builds diferentes em produção: publique `v1.0.1`, `v1.0.2` etc. O atualizador só aceita versão maior.
- O artefato gerado no CI precisa ser assinado com a keystore dos segredos; se os segredos estiverem ausentes, o workflow falha antes de gerar o APK (não publica APK inválido).
