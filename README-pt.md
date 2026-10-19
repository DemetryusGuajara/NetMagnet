# 🧲 NetMagnet (Português)

<p align="center">
  <img src="app/src/main/res/drawable/netmagnet_icon.png" width="130" height="130" alt="NetMagnet Logo" style="border-radius: 26px;" />
</p>

<p align="center">
  <strong>O Gerador Soberano de WebApps e APKs para Android</strong><br>
  <em>A fusão definitiva entre o poder do Hermit e a geração direta no dispositivo do APKTool M.</em>
</p>

---

## 🌐 Traduções
- [🇺🇸 English (Main README)](README.md)
- [🇪🇸 Español](README-es.md)

---

## 💡 O que é o NetMagnet?

O **NetMagnet** nasceu de uma frustração real com navegadores de "Lite Apps" existentes, em especial o **Hermit**:
1. **Problemas com Blobs:** Falhas e travamentos recorrentes ao baixar arquivos gerados via `blob:`.
2. **Seleção de Arquivos Única:** Impossibilidade de selecionar múltiplos arquivos ao mesmo tempo quando sites abrem o seletor.
3. **Confusão nos Recentes (Tela Dividida):** Todos os atalhos usam o mesmo ícone e nome do navegador nos itens recentes do Android, tornando confuso escolher o app certo para dividir a tela.
4. **Dependência de Computador:** A compilação de APKs reais geralmente exigia um computador com Android Studio.

**O NetMagnet soluciona isso unindo o Hermit às capacidades de montagem do APKTool M:**
- **Recursos do Hermit:** Bloqueador de anúncios, remoção automática de avisos/rodapés de cookies (LGPD/GDPR), áudio em segundo plano (WebView não pausado com mídia ativa), Scripts de Usuário (Userscripts), CSS global e Modo Leitor.
- **Recursos do APKTool M:** Constrói, empacota e assina APKs independentes diretamente no próprio aparelho celular, sem computador.
- **Tela Dividida:** Cada WebApp gerado instala como app independente (package único), exibindo nome e ícone reais no carrossel de Apps Recentes.

---

## ✨ Principais Funcionalidades

### 🧲 1. Recorte Preciso de Ícones (1:1) e Catálogo
- **Proporção 1:1 Real:** Carrega imagens sem distorcer proporções retrato ou paisagem.
- **Overlay Escuro de 50%:** Delimita com nitidez a área que será utilizada no ícone final.
- **Trava de Zoom e Movimento:** A imagem nunca escapa da moldura em zoom mínimo.
- **+60 Ícones Minimalistas com Preenchimento:** Catálogo com 12 cores pastéis suaves.
- **Busca Automática de Favicon:** Baixa o ícone de alta resolução (256px) do domínio do site.

### 🚀 2. Identificação nos Recentes para Tela Dividida
- Cada WebApp gera um card independente na lista de aplicativos recentes com nome e ícone personalizados.
- Workflow ágil para multitarefa e tela dividida sem confusão visual.

### 📦 3. Geração de APKs no Próprio Aparelho
- Cria pacotes `.apk` assinados diretamente no celular.
- Permite instalar com um toque pelo instalador nativo do Android ou compartilhar via Bluetooth, WhatsApp, Drive, etc.
- (Fixação na Tela Inicial está fora de escopo — o NetMagnet é uma fábrica de APKs, não um gerenciador de PWAs.)

### 🛡️ 4. Motor Web Aprimorado
- **Ponte Nativa para Blobs:** Converte dados base64 de URLs `blob:` e salva na pasta Downloads.
- **Seletor de Múltiplos Arquivos:** Suporte total a `FileChooserParams.MODE_OPEN_MULTIPLE`.
- **Bloqueio de Rodapés de Cookies:** Suprime banners, popups de consentimento e avisos invasivos.
- **Adblock Integrado:** Intercepta redes de publicidade e rastreadores.
- **Tocar em Segundo Plano:** Mantém o áudio tocando com tela apagada ou durante uso de outros apps.
- **Modo Escuro Forçado:** Injeta estilos escuros com fundo `#121212` e alto contraste.
- **Modo Leitor:** Extrai o artigo principal em tipografia agradável serifada com controle de tamanho de fonte.

### 👥 5. Multi-Contas Isoladas e Favoritos
- Linha inferior da aba lateral com botão de Conta e botão `+` lado a lado.
- Perfis independentes de contas com nome, ícone e cor customizados.
- Favoritos exclusivos de cada conta com nomes completos (sem reticências).

### 💾 6. Backup e Restauração em 4 Partes
Abas separadas para exportar/importar em JSON:
1. **Scripts de Usuário** (`.json`)
2. **Estilos CSS** (`.json`)
3. **Configuração do Site** (Contas e Favoritos)
4. **Configuração do App** (Privacidade e Tema)

---

## 🛠️ Compilação e Desenvolvimento

```bash
./gradlew assembleDebug
```
O APK final será gerado em `app/build/outputs/apk/debug/app-debug.apk`.

O projeto conta com [GitHub Actions Workflow](.github/workflows/build.yml) configurado para build automático a cada push.

---

## ❤️ Apoio e Créditos

- **Repositório:** [https://github.com/DemetryusGuajara/NetMagnet](https://github.com/DemetryusGuajara/NetMagnet)
- **Perfil do Autor:** [DemetryusGuajara](https://github.com/DemetryusGuajara)
- **Projeto desenvolvido com amor ❤️ Por [MediaMind Labs](https://github.com/DemetryusGuajara)**
