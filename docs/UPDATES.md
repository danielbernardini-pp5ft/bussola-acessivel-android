# Atualizações

O aplicativo verifica novas versões nas **GitHub Releases** do repositório `danielbernardini-pp5ft/bussola-acessivel-android`, baixa o APK por HTTPS, verifica a integridade e a autenticidade e entrega ao **instalador oficial do Android**. Não há root, não há instalação silenciosa e não há servidor próprio.

## Verificação

- **Manual:** Configurações → Atualizações → **Verificar atualizações**.
- **Automática:** `UpdateWorker` (WorkManager, trabalho único periódico) verifica a cada intervalo configurável (6, 12, 24, 48 ou 72 h; padrão 24 h). É reagendado ao abrir o aplicativo quando o intervalo muda.
- Consulta: `GET https://api.github.com/repos/<owner>/<repo>/releases/latest` (sem token; limite anônimo do GitHub). Usa apenas HTTPS e apenas hosts do GitHub (`api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`).
- Considera uma release com: asset `.apk` (preferência por nome com `bussola`), não rascunho, e tag/versão maior que a instalada (`Version.parse`: `v1.2.3`, `1.2.3-rc1`, `1.2.3` comparando major/minor/patch e pré-lançamento). Sem release ou sem versão maior → "Você está usando a versão mais recente (1.0.0)." Falha de rede → "Não foi possível verificar atualizações." (com o motivo).

## Hash SHA-256 — obrigatório

O atualizador **só aceita** atualizações com SHA-256 conhecido e válido:

1. Asset **`SHA256SUMS.txt`** na release, contendo linhas no formato `<sha256>  <arquivo.apk>` (uma ou mais linhas; o hash correspondente ao APK do asset escolhido é usado). É o formato gerado pelo workflow de release.
2. Se a release não tiver `SHA256SUMS.txt`, usa o campo `digest` da API (`sha256:<64 hex>`) do próprio APK.

Sem nenhum dos dois → erro "A release não informa o hash SHA-256 do pacote. Atualização recusada por segurança." (nada é baixado).

## Download

- `UpdateManager.downloadUpdate(release)` baixa o APK por HTTPS com redirecionamentos seguidos **somente** para hosts permitidos; tamanho máximo 200 MB; progresso em porcentagem na tela.
- O arquivo é salvo em `cacheDir/updates/atualizacao.apk`.
- O hash é recalculado sobre o arquivo baixado; se divergir do informado → "O arquivo baixado não corresponde ao hash SHA-256 publicado. Download descartado." e o arquivo é apagado.

## Verificação antes de instalar

`UpdateManager.validatePackage(apk, installed, info)`: com `PackageManager.getPackageArchiveInfo`:

1. O pacote do APK tem o mesmo `applicationId` do aplicativo instalado.
2. `versionCode` do APK é maior que o instalado.
3. `minSdkVersion` do APK é compatível com o Android do aparelho.
4. **Assinatura digital:** o certificado de assinatura do APK é idêntico ao do aplicativo instalado (comparação de bytes do certificado). Diferente → "A assinatura digital do pacote não corresponde à do aplicativo instalado. Instalação bloqueada por segurança."
5. Revalidação do SHA-256 do arquivo em disco.

Se qualquer etapa falhar, a instalação não é solicitada.

## Instalação

- Somente pelo **instalador oficial**: `FileProvider` (`${applicationId}.fileprovider`) + `Intent.ACTION_VIEW` com `application/vnd.android.package-archive`, `FLAG_GRANT_READ_URI_PERMISSION` e `FLAG_ACTIVITY_NEW_TASK`.
- O sistema mostra a tela de confirmação de instalação; o usuário confirma. Em Android 8+: requer permissão **"Instalar aplicativos desconhecidos"** (fontes desconhecidas) para o Bússola Acessível, solicitada em Configurações do Android quando ausente (`ACTION_MANAGE_UNKNOWN_APP_SOURCES`). Se não houver instalador disponível, a tela informa.
- Os dados do aplicativo (Room e DataStore) são preservados na atualização.
- Em MIUI, pode ser necessário ativar "Instalar via USB" ou permitir a instalação quando o sistema pedir (veja [INSTALLATION.md](INSTALLATION.md)).

## Notificações e opções

- Quando o `UpdateWorker` encontra uma versão maior (e o usuário não marcou "Ignorar esta versão"), publica uma notificação (canal "Atualizações") que abre o aplicativo na tela de atualizações (`MainActivity.EXTRA_OPEN_UPDATES`). Requer permissão de notificações no Android 13+ (solicitada ao abrir o aplicativo, de forma opcional).
- Diálogo de atualização: versão, novidades, botões **Baixar e instalar**, **Lembrar depois** e **Ignorar esta versão**.
- "Ignorar esta versão" fica salvo (tag/versão ignorada) e a oferta não é repetida para a mesma versão.

## Por que é seguro

- Origem fixa (repositório do projeto) e HTTPS com hosts validados.
- Integridade por SHA-256 obrigatório.
- Autenticidade pela assinatura digital do APK, comparada à do aplicativo instalado (ninguém sem a chave de release consegue gerar um APK aceito).
- Versão estritamente maior e pacote idêntico impedem rebaixamento ou troca de aplicativo.
- Sem root, sem `INSTALL_PACKAGES` privilegiado, sem silenciamento: a instalação depende sempre do instalador do sistema e da confirmação do usuário.

## Tratamento de falhas

Todas as mensagens são exibidas em texto e anunciadas pelo leitor (região "live" / área de status):

- sem internet/DNS/SSL/TLS: "Não foi possível verificar atualizações.";
- release sem APK: "A release mais recente não contém um APK para atualização.";
- release sem hash: recusa;
- hash divergente: descarta o download;
- pacote/versão/assinatura inválidos: bloqueia a instalação com mensagem específica;
- instalador ausente: informa.
