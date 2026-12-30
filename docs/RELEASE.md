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

## Checklist antes de tornar o repositório público

- [ ] Nenhum `.jks`, senha, `keystore.properties`, `local.properties` ou evidência local no histórico (`git log --all --stat`).
- [ ] `gh repo view` confirma a visibilidade; o usuário autorizou torná-lo público.
- [ ] Segredos de assinatura configurados antes de criar a primeira tag.
- [ ] README, licença, documentação e CHANGELOG revisados.
- [ ] Release publicada com APK assinado e `SHA256SUMS.txt`.
