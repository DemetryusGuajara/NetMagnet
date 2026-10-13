# Guia de Releases, Diagnóstico (-log) e Publicação na Play

> Documento operacional do projeto NetMagnet. Não contém senhas nem chaves.
> Senhas da keystore: arquivo `comunicação_interna.md` (só no seu PC, nunca commitado).

---

## 1. O que cada release contém

Todo push no `main` gera automaticamente um release `build-<sha>` com **3 arquivos**:

| Arquivo | O que é | Quando usar |
|---|---|---|
| `NetMagnet-vX.Y.Z.apk` | APK **oficial**, assinado com a chave de upload | Uso normal / distribuir para teste |
| `NetMagnet-vX.Y.Z-log.apk` | **Gêmea idêntica** (mesmo pacote, mesma assinatura), mas registra tudo em arquivo | Diagnosticar bugs e crashes (ver §4) |
| `NetMagnet-vX.Y.Z.aab` | **App Bundle**, assinado com a chave de upload | Submissão no Google Play (ver §5) |

O nome do arquivo acompanha automaticamente o `versionName` de `app/build.gradle.kts`
(o workflow lê de lá — não precisa renomear nada na mão).

Releases versionados (`v*`, ex.: tag `v1.0.0`, ou manual via Actions → Run workflow → `version`)
geram os mesmos 3 arquivos com o nome da tag.

---

## 2. Como baixar e instalar

1. Abra https://github.com/DemetryusGuajara/NetMagnet/releases
2. Entre no release desejado (o mais recente fica marcado como **Latest**).
3. Baixe o arquivo e instale no celular (permita "instalar apps desconhecidos" se pedido).
4. A versão instalada aparece em **Settings → Sobre** como `vX.Y.Z` (oficial) ou
   `vX.Y.Z-log` (diagnóstico). O app de diagnóstico aparece no launcher como
   **"NetMagnet (Log)"** para não confundir.

> Oficial e -log têm **mesmo pacote e mesma assinatura**: instalam uma por cima
> da outra sem conflito e sem perder dados.

---

## 3. Versões: onde ficam e como mudar

Em `app/build.gradle.kts`:

```kotlin
versionCode = 1       // número inteiro — a Play exige que SUBA a cada upload
versionName = "1.0.0" // nome visível — aparece no app e no nome dos arquivos
```

Regras:

- **Teste local / GitHub releases:** pode manter como está; cada commit gera release normalmente.
- **Nova submissão na Play:** `versionCode` tem que ser **maior que o anterior**
  (ex.: 1 → 2) e normalmente se sobe o `versionName` junto (ex.: `1.0.0` → `1.0.1`).
  A Play **recusa** reenvio com `versionCode` repetido.
- Para mudar, peça ao assistente ("faz o bump para versionCode 2 / 1.0.1")
  ou edite as duas linhas e commite — o próximo push gera release com o novo nome.

---

## 4. Variante `-log`: diagnóstico de bugs/crashes (sem root)

### 4.1 O que ela faz

Só existe na variante `-log` (a oficial tem esse código desligado, custo zero).
Desde a primeira linha do app ela:

- grava marcador de cada inicialização em
  `Android/data/com.aistudio.netmagnet.kpxqza/files/logs/netmagnet-log.txt`
  (captura contínua do logcat, rotação ~1 MB — sem permissão, sem root);
- num crash, salva relatório completo em `logs/crash-<data-hora>.txt`
  (versão, aparelho, Android, thread, stack trace + últimas linhas do log);
- na abertura seguinte ao crash, **copia sozinha** o relatório para
  `Downloads/NetMagnet/` e avisa com Toast;
- tem botão **Settings → Sobre → "Exportar log de diagnóstico"**, que junta
  tudo num `.txt` e abre o compartilhamento (WhatsApp, Drive, e-mail…).

### 4.2 Passo a passo para reportar um bug

1. Instale o `NetMagnet-vX.Y.Z-log.apk` do release mais recente.
2. Use o app até o bug/crash acontecer (não precisa apertar nada especial).
3. Se crashou: reabra o app — ele copia o relatório para `Downloads/NetMagnet/`.
   Se não crashou (bug visual/comportamento): abra **Settings → Sobre →
   "Exportar log de diagnóstico"**.
4. Envie o `.txt` ao desenvolvedor (o nome do arquivo já contém data/hora).
5. Opcional avançado: via USB no PC, a pasta
   `Android/<pacote>/files/logs/` mostra o log contínuo completo.

### 4.3 Onde fica o código

- `app/src/main/java/com/example/diag/LogCollector.kt` — o coletor;
- `NetMagnetApp.onCreate()` — instala o coletor (só quando `FILE_LOGGING=true`);
- `app/build.gradle.kts` → `buildTypes { log { … } }` — define a variante
  (mesma assinatura release, `versionNameSuffix = "-log"`);
- `app/src/log/res/values/strings.xml` — label "NetMagnet (Log)".

---

## 5. Assinatura: chave de upload e secrets (resumo)

- Chave privada: `my-upload-key.jks` (alias `upload`, RSA 2048) — **na raiz do
  projeto, gitignored, NUNCA commitada**. É a identidade do app.
- O CI restaura ela a partir do secret `KEYSTORE_BASE64` e usa
  `STORE_PASSWORD` / `KEY_PASSWORD` (secrets do repo) para assinar APK + AAB.
- **Backup obrigatório (manual, uma vez):** copiar o `.jks` para pendrive/nuvem
  pessoal + guardar as senhas (em `comunicação_interna.md`, só local) num cofre
  de senhas. **Sem essa chave, nunca mais dá para atualizar o app instalado
  nem publicar update com o mesmo pacote.**

Debug × release: o APK de release **não** é "debug" — é assinado com sua chave,
`debuggable=false` e sem dependências de desenvolvimento. (Detalhes: ver
histórico do chat; em uso normal, nome/ícone/versão são iguais.)

---

## 6. Publicação no Google Play — passo a passo

Pré-requisitos: conta de desenvolvedor ($25, pagamento único) e o `.aab` do release.

1. **Crie o app** no [Play Console](https://play.google.com/console):
   *Create app* → nome "NetMagnet" → idioma padrão → app (não jogo) → gratuito/pago
   → declarações (inclui anúncios? não) → crie.
2. **Assinatura (Play App Signing):** em *Setup → App signing*, a Play pede sua
   **chave de upload** (a nossa, SHA1 anotado no arquivo interno). Envie/registre
   conforme o Console pedir. A partir daí a Play reassina com a chave dela —
   fluxo padrão.
3. **Primeiro upload:** *Release → Production (ou Internal testing)* →
   *Create new release* → envie o `NetMagnet-vX.Y.Z.aab`.
   `versionCode = 1` está certo para a primeira vez.
4. **Preencha o obrigatório:** questionário de conteúdo, público-alvo, seção
   *Data safety* (segurança dos dados), categoria, contato, política de privacidade
   (URL — será preciso hospedar uma página simples), ícone/banner/screenshots.
5. **Permissão sensível — `REQUEST_INSTALL_PACKAGES`:** como instalar os APKs
   gerados **é a função central** do NetMagnet, a Play pede uma declaração de uso
   (formulário + às vezes vídeo demonstrando). Justificativa pronta:
   *"Core functionality is installing the standalone APKs the app generates
   on-device; without it the app cannot deliver its primary feature."*
6. **Atualizações futuras:** suba `versionCode` (+1 no mínimo) e `versionName`,
   commite, baixe o novo `.aab` do release e envie como nova release no Console.
7. **Dica:** suba primeiro em **Internal testing** (só você acessa), valide, e só
   depois promova para Production — evita surpresa com revisão.

> Firebase (quando for ligar de verdade): registre o SHA1 da chave de upload no
> console do Firebase e baixe o `google-services.json` correspondente.

---

## 7. Mapa rápido dos arquivos

| Assunto | Arquivo |
|---|---|
| Pipeline (build, assinatura, releases, AAB) | `.github/workflows/build.yml` |
| Versão do app / tipos de build | `app/build.gradle.kts` |
| Coletor de logs | `app/src/main/java/com/example/diag/LogCollector.kt` |
| Instalação do coletor | `app/src/main/java/com/example/NetMagnetApp.kt` |
| Botão exportar log | `app/src/main/java/com/example/wrapper/components/SettingsDialog.kt` |
| Label da variante -log | `app/src/log/res/values/strings.xml` |
| Keystore (local, gitignored) | `my-upload-key.jks` |
| Senhas (local, gitignored) | `comunicação_interna.md` |
| Este guia | `docs/GUIA-DE-PUBLICACAO.md` |
