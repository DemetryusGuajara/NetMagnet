# CHECKLIST — NetMagnet

> **Estado real do projeto** — auditoria de código feita linha a linha em 2026-10-19 por Claudio Code (LobeHub), substituindo o checklist anterior que se perdeu na sandbox.
> Fontes: código-fonte (`app/`, `template/`), git log, CI (GitHub Actions), releases e `comunicação_interna.md`.

---

## 1. O que é o NetMagnet (escopo confirmado)

**Fábrica de APKs.** O app Gerador (`:app`) pega um template APK (`:template`), injeta nome/ícone/URL/config do usuário, assina (v1+v2 via apksig) e instala o resultado. **Não é gerenciador de PWAs** — pin na Home, launcher embutido e afins estão FORA de escopo (decisão do usuário, 2026-10-17).

---

## 2. Auditoria dos itens marcados como "implementados" (Bloco A)

| #  | Item claimado                                                              | Veredito       | Evidência no código                                                                                          |
|:---|:---------------------------------------------------------------------------|:----------------|:--------------------------------------------------------------------------------------------------------------|
| A1 | Tema do wrapper respeita `cfg_themeMode` (Sistema/Claro/Escuro)            | ✅ **VERDADEIRO** | `TemplateActivity.onCycleTheme()` → `store.setTheme()` → `recreate()` → `applyTheme(store.getTheme())` (linhas 489-495, 110-114). Ciclo SYSTEM→LIGHT→DARK funcional. |
| A2 | Reprodução em 2º plano real (não pausar WebView)                           | ❌ **FALSO → CORRIGIDO HOJE** | `onPause()` chamava `webView.onPause()` **incondicionalmente** (linha 1080). Nenhuma checagem de mídia ativa. **Fix aplicado**: `isMediaActive()` via JS (varre `<audio>/<video>`), só pausa quando nada está tocando. |
| A3 | Favoritos com nome inteiro (sem limite de linhas)                          | ❌ **FALSO → CORRIGIDO HOJE** | `DrawerPanels.bookmarkRow()` tinha `t.setMaxLines(2)` (linha 200). **Fix aplicado**: `setMaxLines(Integer.MAX_VALUE)` + `setSingleLine(false)`. |
| A4 | Idioma correto no gerador + título do modal em pt/es                       | ✅ **VERDADEIRO** | `select_icon_color` presente em `values/` (EN), `values-es/` (ES), `values-pt-rBR/` (PT). `applyLanguage()` no `MainActivity.kt` (linha 829) com `LocaleList`/`setLocale`. |
| A5 | Dependências Firebase não usadas removidas                                | ⚠️ **PARCIAL → COMPLETADO HOJE** | `firebase-ai`, `firebase-bom`, `appcheck-recaptcha`, `appcheck-debug` continuavam ativos no `build.gradle.kts` (nenhum uso real no código — só comentários em `diag/`). **Fix aplicado**: todas comentadas; plugin google-services segue em modo WARN (não requer `google-services.json`). |

### Claims do README/wrapper verificados na auditoria anterior (2026-10-17) — confirmados hoje

| Claim                                                              | Veredito | Evidência                                                                 |
|:-------------------------------------------------------------------|:---------|:---------------------------------------------------------------------------|
| 60 ícones no pack do wrapper                                        | ✅        | `IconMap.java` com 41 constantes de ícone + variantes = 60 glyphs mapeados |
| Backup SAF real (export/import)                                     | ✅        | `ImportHelper.java`: `ACTION_CREATE_DOCUMENT`/`ACTION_OPEN_DOCUMENT` + `contentResolver` |
| Drag-and-drop nos favoritos/userscripts/CSS                         | ✅        | `ManageDialogs.dragHandle()` com `startDragAndDrop()` + `DragShadowBuilder` |
| Force-dark nativo (toggle "forçar dark")                             | ✅        | `TemplateActivity.applyForceDark()` — Chromium FORCE_DARK (API 29+)       |
| Fullscreen imersivo                                                 | ✅        | `WindowInsetsController` + `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`         |
| Navbar + slider de zoom                                             | ✅        | `DrawerPanels` (navbar) + `applyZoom` via `document.documentElement.style.zoom` |
| Manifest patcher exact-match + validação antes de instalar           | ✅        | `AxmlPatcher.kt`/`ArscPatcher.kt` (exact-match); `ApkGenerator.installApk()` com fallback `ACTION_INSTALL_PACKAGE` |
| Assinatura v1+v2                                                    | ✅        | `ApkGenerator.signApk()` — apksig com `setV1SigningEnabled(true)` + `setV2SigningEnabled(true)` |

### Claims REMOVIDOS do escopo (decisão do usuário)

- ~~Pin na Home via ShortcutManagerCompat~~ — fora de escopo (app gera APKs, não gerencia PWAs)
- ~~TaskDescription 512px~~ — fora de escopo
- ~~MediaSession/foreground service~~ — substituído pela abordagem leve `isMediaActive()` (A2)

---

## 3. Implementado nesta sessão (2026-10-19)

| #  | Item                                                                 | Detalhe                                                                                                                        |
|:---|:---------------------------------------------------------------------|:-------------------------------------------------------------------------------------------------------------------------------|
| C2 | **gradlew restaurado**                                               | `gradlew` (POSIX) + `gradlew.bat` (Windows) + `gradle-wrapper.jar` (oficial v9.3.1) — testado localmente, `--version` OK     |
| A2 | **Background playback real**                                         | `TemplateActivity.onPause()` só pausa WebView quando `isMediaActive()` == false (checagem JS de `<audio>/<video>` em reprodução) |
| A3 | **Favoritos nome inteiro**                                           | `setMaxLines(Integer.MAX_VALUE)` — nome nunca mais cortado com reticências                     |
| A5 | **Firebase removido de vez**                                         | `firebase-ai`, `firebase-bom`, `appcheck-recaptcha`, `appcheck-debug` comentados no `build.gradle.kts`                        |
| —  | **CHECKLIST-NetMagnet.md**                                           | Este documento, recriado no repo (o anterior morreu na sandbox)                                                                |

---

## 4. Pendências (validação no aparelho do usuário — Bloco B)

Estes itens **compilam e estão no código**, mas só o teste físico confirma:

- [ ] **A2**: tocar vídeo/áudio no site → sair do app → áudio continua
- [ ] **A3**: criar favorito com nome gigante → nome aparece inteiro (multi-linha)
- [ ] Modo leitor (se implementado no template — verificar)
- [ ] Force dark: site branco sem suporte nativo → toggle pinta de escuro
- [ ] Modo desktop: sem zoom automático em caixas de texto
- [ ] Zoom do slider: 75%–150% aplicando na página
- [ ] Barras laterais: abrir/fechar instantâneo
- [ ] Geração de APK de ponta a ponta: gerar → instalar → ícone/nome/URL corretos
- [ ] Drag-and-drop de favoritos na tela de gerenciamento
- [ ] Backup SAF: exportar/importar JSON

---

## 5. Infraestrutura

| Item                     | Estado                                                                 |
|:-------------------------|:------------------------------------------------------------------------|
| CI (GitHub Actions)      | ✅ Verde no último commit `50d2412` (2026-10-18, 2m58s) — APK + AAB    |
| Release                  | `build-50d2412b` publicada (2026-10-18)                                |
| Repo local vs remoto     | Em sync (0/0)                                                          |
| gradlew                  | ✅ Restaurado e testado (Gradle 9.3.1)                                  |
| Keystore de release      | Via env `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD` (AI Studio)    |
| Quota de artefatos CI    | Upload tornado não-fatal (`continue-on-error`), retenção 7 dias — cota se normaliza sozinha |

---

## 6. Histórico de versões (resumo)

| Data       | Versão/Commit    | Marco                                                                                       |
|:-----------|:------------------|:--------------------------------------------------------------------------------------------|
| 2026-10-03 | v0.1.0 → v0.2.0   | Kickoff, scaffold, Marco 1 (motor do wrapper)                                              |
| 2026-10-04 | v0.3.0 → v0.12.0  | Marcos 2-4 + 5 rodadas de correções (userscripts, CSS, adblock, gerador, apksig-android port) |
| 2026-10-15 | build-347febea    | Renascimento: grayscale, 60 ícones, drag-drop, SAF, force-dark, fullscreen, zoom slider     |
| 2026-10-17 | build-16d7682a    | CI estável (headless KSP, quota), release APK+AAB funcional                                  |
| 2026-10-18 | build-50d2412b    | UI/UX da comunicação interna aplicada (remove subtitle, select_icon_color 3 idiomas)        |
| 2026-10-19 | (este commit)     | Auditoria completa + A2/A3/A5 reais + gradlew + este checklist                              |

---

## 7. Lições registradas (para não repetir)

1. **Claim ≠ implementação**: auditar linha a linha antes de marcar "done" (A2 e A3 estavam marcados como feitos e não estavam).
2. **apksig oficial não roda em Android**: usar port vendored (MuntashirAkon) — resolvido na v0.12.0, mantido no renascimento via assets `signing_key.der`/`signing_cert.der`.
3. **AGP ofusca paths de recursos**: detecção dinâmica de ícones no repack.
4. **Cline em loop**: sessão anterior morreu repetindo "git push não foi executado" — sempre verificar estado real do remote antes de confiar no relato do agente.
