# CHECKLIST — NetMagnet

> **Estado real do projeto** — auditoria de código linha a linha (2026-10-19, Claudio Code/LobeHub).
> Fontes: código-fonte (`app/`, `template/`), git log, CI, releases, `comunicação_interna.md` e crash log do usuário.

---

## 1. Escopo confirmado

**Fábrica de APKs.** O Gerador (`:app`) pega o template APK (`:template`, Java puro — TemplateActivity/DrawerPanels/SettingsScreen/WebBits/DataStore), injeta nome/ícone/URL/config, assina (v1+v2) e instala. **Não é gerenciador de PWAs** — pin na Home e launcher embutido estão FORA de escopo (decisão do usuário, 2026-10-17).

---

## 2. Auditoria dos itens "implementados" (trabalho perdido da sessão cloud — reexecutado)

| #  | Item                                    | Estado anterior (auditoria)                  | Estado agora (commits d02f465 + 659ee38 + este)                                                                                          |
|:---|:----------------------------------------|:----------------------------------------------|:------------------------------------------------------------------------------------------------------------------------------------------|
| A1 | Tema respeita `cfg_themeMode`          | ❌ `UiKit.isDark()` só lia o sistema           | ✅ **FIX REAL**: `UiKit.setThemeOverride()` (LIGHT/DARK/null) propagado pelo `applyTheme()` ANTES da UI — todas as cores consultam o override |
| A2 | Reprodução em 2º plano real            | ❌ `onPause()` pausava WebView incondicional    | ✅ **FIX REAL v2**: bridge `NetMagnetMediaBridge` + `MEDIA_STATE_BRIDGE_JS` (JS reporta play/pause/ended → flag Java `volatile mediaPlaying`); `onPause()` só pausa quando `!mediaPlaying`. (v1 com evaluateJavascript era bug: callback assíncrono nunca chegava a tempo) |
| A3 | Favoritos com nome inteiro             | ❌ `setMaxLines(2)` na linha 200               | ✅ `setMaxLines(Integer.MAX_VALUE)` + `setSingleLine(false)` — nome nunca cortado                                                                 |
| A4 | Título do modal em pt/es                | ✅ já era verdadeiro (commit 50d2412 do Cline) | ✅ mantido                                                                                                                                   |
| A5 | Remover Firebase não usado             | ⚠️ parcial (deps ainda ativas)                 | ✅ `firebase-ai`/`bom`/`appcheck-recaptcha`/`appcheck-debug` comentados; plugin google-services em WARN (não requer google-services.json)     |
| C1 | READMEs honestos                       | ❌ claims falsos (512px, MediaSession, pin)    | ✅ Todos os 3 READMEs corrigidos — claims removidos/substituídos pela realidade                                                              |
| C2 | Restaurar gradlew                      | ❌ inexistente                                  | ✅ `gradlew` + `gradlew.bat` + `gradle-wrapper.jar` (oficial 9.3.1) restaurados e testados                                                     |

---

## 3. 🔴 CRASH CRÍTICO corrigido nesta sessão

**Sintoma** (crash log do usuário, 2026-10-19 16:14): `RuntimeException: Cannot find implementation for com.example.data.db.AppDatabase. AppDatabase_Impl does not exist. Is Room annotation processor correctly configured?`

**Causa raiz**: o commit `70e27a3` ("Fix CI: remove KSP to avoid AWT headless issue") removeu o **processador de anotações do Room** para contornar um bug do **KSP1 daemon** (usava APIs AWT/IntelliJ em ambiente headless do CI). Sem o processador, o Room não gera `AppDatabase_Impl` — o app compila (Room usa reflection em runtime) mas **crasha na primeira tela** ao instanciar o banco.

**Tentativa 1 (kapt) — falhou**: kapt é incompatível com o built-in Kotlin support do Gradle 9 + Kotlin 2.2 (`"The 'org.jetbrains.kotlin.kapt' plugin is not compatible with built-in Kotlin support"`).

**Fix final (KSP2)**: o KSP 2.x roda **in-process** dentro do compilador Kotlin (o `kotlin.compiler.execution.strategy=in-process` já estava no `gradle.properties`) — **o daemon AWT problemático não existe mais no KSP2**. Restaurado `alias(libs.plugins.google.devtools.ksp)` + `ksp(libs.androidx.room.compiler)` + `ksp.useKSP2=true` + `ksp.incremental=false`.

**Prova**: APK da release `build-aef25c55` verificado — `AppDatabase_Impl` presente no `classes4.dex`. ✅

---

## 4. Claims do wrapper verificados (auditoria anterior + hoje)

| Claim                          | Veredito | Evidência                                                                                     |
|:-------------------------------|:---------|:------------------------------------------------------------------------------------------------|
| 60 ícones no pack               | ✅        | `IconMap.java` (41 constantes + variantes = 60 glyphs)                                         |
| Backup SAF real                 | ✅        | `ImportHelper.java`: `ACTION_CREATE_DOCUMENT`/`ACTION_OPEN_DOCUMENT`                            |
| Drag-and-drop favoritos/scripts/CSS | ✅    | `ManageDialogs.dragHandle()` com `startDragAndDrop()`                                           |
| Force-dark nativo               | ✅        | `TemplateActivity.applyForceDark()` — Chromium FORCE_DARK (API 29+)                            |
| Fullscreen imersivo             | ✅        | `WindowInsetsController` + `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`                             |
| Navbar + slider zoom            | ✅        | `DrawerPanels` + `applyZoom` via `document.documentElement.style.zoom`                          |
| Manifest patcher exact-match    | ✅        | `AxmlPatcher.kt`/`ArscPatcher.kt`; `ApkGenerator.installApk()` com fallback                      |
| Assinatura v1+v2               | ✅        | `ApkGenerator.signApk()` — apksig, assets `signing_key.der`/`signing_cert.der`                  |
| Modo leitor                     | ✅        | `READER_EXTRACTOR_JS` + `NetMagnetReaderBridge` + `openReader()`                                |

---

## 5. Pendências — validação no aparelho do usuário (Bloco B)

- [ ] **App abre sem crash** (fix kapt — o teste mais urgente)
- [ ] A2: tocar vídeo/áudio → sair do app → áudio continua
- [ ] A3: favorito com nome gigante → nome inteiro visível
- [ ] A1: tema Escuro com sistema claro → UI toda escura (e vice-versa)
- [ ] Force dark em site sem suporte nativo
- [ ] Modo desktop: sem zoom automático em caixas de texto
- [ ] Zoom do slider (75–150%)
- [ ] Barras laterais instantâneas
- [ ] Geração de ponta a ponta: gerar → instalar → ícone/nome/URL corretos
- [ ] Drag-and-drop, backup SAF, modo leitor

---

## 6. Infraestrutura

| Item                    | Estado                                                                 |
|:------------------------|:------------------------------------------------------------------------|
| CI (GitHub Actions)     | ✅ Verde (últimos 3 commits) — **todo build é na nuvem** (decisão do usuário: JAMAIS build local) |
| Release                 | `build-50d2412b` (18/10) — próxima sai com este commit                 |
| gradlew                 | ✅ Restaurado (9.3.1)                                                   |
| debug.keystore          | Gerado pelo CI em cada run (workflow)                                  |
| Keystore release        | Via env (`KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD`)               |
| Quota artefatos CI      | Upload não-fatal (`continue-on-error`), retenção 7 dias                 |

---

## 7. Lições registradas

1. **Claim ≠ implementação**: A1/A2/A3/A5 estavam marcados "Done" pela sessão cloud e NENHUM estava no disco. Auditar linha a linha sempre.
2. **Remover processador de anotações "resolve" o CI mas mata o app**: o commit 70e27a3 tirou o KSP por bug AWT headless — o app passou a compilar sem gerar `AppDatabase_Impl` → crash em runtime. Solução certa: **KSP2 in-process** (sem daemon, sem AWT).
3. **kapt não existe mais no Gradle 9 + Kotlin 2.2**: "not compatible with built-in Kotlin support". Caminho único: KSP.
4. **evaluateJavascript é assíncrono**: nunca usar callback dele dentro de `onPause()` — o callback chega depois do pause. Padrão correto: bridge `addJavascriptInterface` + flag `volatile`.
5. **apksig oficial não roda em Android**: port vendored (MuntashirAkon) — mantido via assets `signing_key.der`/`signing_cert.der`.
6. **AGP ofusca paths de recursos**: detecção dinâmica de ícones no repack.
7. **Wrapper = `:template`**: a sessão do Cline procurou nomes antigos (WrapperScreen.kt) e concluiu que "não existia". O wrapper é Java puro em `template/src/main/java/com/netmagnet/template/`.
8. **Build JAMAIS local**: todo build na nuvem do GitHub (decisão do usuário — economia de recursos da máquina).
