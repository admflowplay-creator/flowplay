# FLOW PLAY (Uma Divisão Nexus Flow): front-end Android (TV + Mobile) e Web

Centro de entretenimento **unificado** (modelo Apple TV / Prime Video, sem chave de modos), navegado por um
**Dock central flutuante de vidro** (estilo Apple TV OS):

- **Barra superior:** logo FLOW PLAY + "NEXUS FLOW DIVISION" à esquerda; 🔍, avatar e relógio à direita.
  - No centro, o Dock `[ 🍿 Início • 🎬 Filmes • 📺 Séries • 📡 Canais • 🔖 Minha Lista ]`: cápsula Warm Slate 65%,
    borda fina, sombra; a aba ativa ganha a pílula Sunset → Magenta.
  - **Celular:** o mesmo Dock flutua na base da tela (bottom nav de vidro), com as mesmas abas e hierarquia.
- **Início** (`StreamingHomeScreen` / `StreamingHomeMobile`): hero "Em Alta", hubs, Continuar Assistindo,
  **Canais ao vivo • Agora na TV** (o card sintoniza e abre a aba Canais), Filmes Recentes, Séries em Destaque e Minha Lista.
  - **Carrossel do hero:** 5 destaques com selo ("🔥 EM ALTA #1", "★ 9.4 • MAIS BEM AVALIADO", "RECÉM-ADICIONADO").
    - Troca a cada 15 s em crossfade, com pílulas que mostram o progresso.
    - Na TV, ◀ e ▶ nas pontas dos botões trocam o slide; no celular, por swipe.
    - A rotação pausa com foco no hero, detalhes abertos, som ligado ou hero fora da tela.
    - A prévia muda entra após 1,5 s por cima do backdrop, com botão de som.
  - **Hubs de plataformas:** Netflix, Prime Video, Max, Disney+, Apple TV+ e Globoplay, com wordmarks tipográficos (logos oficiais exigem licença). Filtram as fileiras e mostram "✕ Limpar filtro".
  - **Prévia no foco (TV):** depois de 650 ms, o pôster focado cresce (1.15x), mostra a prévia muda, as ações ▶ / + (Minha Lista) / ⌄ (detalhes) e os metadados. Pressione ▼ para chegar às ações.
  - **Toque no celular:** abre os detalhes direto.
  - **Detalhes na mesma tela:** overlay na TV e bottom sheet no celular. Séries têm seletor de temporada e lista de episódios tocáveis. O foco volta ao item de origem.
  - **Prévias:** cada uma é uma instância própria de ExoPlayer (`core/player/PreviewVideo.kt`), sobre TextureView, liberada ao sair da tela.
  - **Imagens:** ficam em `core/src/main/assets/media`; créditos em `web/src/data/media-credits.json`.
  - **Emulador:** o decodificador H.264 do emulador (goldfish) pode falhar. Teste vídeo em aparelho real.
- **Filmes / Séries / Minha Lista:** `TvCatalogScreen` (fileira "Todos" + uma por plataforma) e `MobileTitleGrid` (grade + detalhes).
- **Canais** (`TvChannelsScreen` / `ChannelsMobile`):
  - O player ao vivo ocupa ~45% da altura na TV e mostra "[● AO VIVO] TV GLOBO HD • Canal 005", "Jornal Nacional • Ao Vivo", o horário com progresso e "A seguir: Novela das Nove – 21:30".
  - Botões: Tela Cheia, Áudio / Legendas e Assistir do início.
  - Pílulas de categoria: Favoritos, Canais Abertos, Esportes, Filmes, Séries & Variedades, Notícias e Documentários.
  - Abaixo, a grade "Agora na TV".
  - Entrar na aba sintoniza o canal em destaque; sair dela (para outra aba) para o ao vivo (`enterChannels`/`leaveChannels`).
- **Conta, busca e perfil:**
  - **Login (`FlowLoginScreen`, compartilhada):** pede nome e e-mail, ou deixa continuar como convidado. A sessão fica em `SessionStore` (SharedPreferences).
  - **Avatar:** mostra a inicial do nome (ou do e-mail); para convidado, "C".
  - **🔍 Busca:** filtra em tempo real filmes, séries e canais ao vivo, sem diferenciar acentos (`core/ui/CatalogSearch.kt`). Considera nome, gênero/tags, plataforma, programa e categoria. Os resultados vêm em "Filmes & Séries" e "Canais ao vivo".
    - TV: teclado virtual pelo D-pad (A–Z, 0–9, espaço, apagar, limpar). ▼ vai aos resultados, ▲ volta; Voltar fecha.
    - Celular: campo com o teclado do sistema e foco automático.
  - **👤 Perfil:** gaveta de vidro à direita (TV) ou bottom sheet (celular).
    - Mostra conta, assinatura (dados de demonstração) e "Abrir o app em" (Início ou Canais, persistido e aplicado ao abrir).
    - Traz o atalho para o Programa de Parceiros & Revenda (QR para flowplay.com.br/parceiros) e "Sair da conta", que volta ao login.
- **Tela de Pausa com anúncio imersivo** (Pause Ad): criativo full-screen, mini-player PiP com o frame pausado,
  "✕ Fechar anúncio" e pílula do programa de parceiros com QR Code. Vale ao pausar VOD **e** canais ao vivo.

Identidade **Liquid Kinetic (Opção 03)**: Obsidian Black `#09090F`, Sunset Amber `#FF5500`,
Vivid Magenta `#FF007A`, Flow Violet `#6800FF`, Warm Slate `#181620`, Pure White `#FFFFFF`.

## Como abrir

1. Android Studio atual (JBR 25) → *Open* → pasta `FlowPlay`.
2. Toolchain: Gradle 9.6 (wrapper incluso), AGP 9.5 com Kotlin embutido, Kotlin 2.2.10, compileSdk 37.
3. Rode `:app-tv` num emulador **Android TV (1080p)** e `:app-mobile` num emulador de celular ou tablet.

## Estrutura

```
:core
 ├─ model/            VideoItem (+EpgProgram), ChannelGroup (+GroupIcon), PauseAd (+AdEventType)
 ├─ data/             MediaRepository + FakeMediaRepository
 │   └─ local/        "Room simulado": entidades, DAOs e InMemoryFlowDatabase (progresso, favoritos, eventos de anúncio)
 ├─ ads/              PauseAdRepository (campanhas) + PauseAdManager (rotação, frequency cap, tracking)
 ├─ player/           FlowPlayerController (ExoPlayer único, StateFlow + eventos), FlowVideoSurface
 ├─ qr/               QrCodeGenerator (ZXing) + QrCodeImage
 ├─ ui/               FlowViewModel (compartilhado TV/Mobile) + FlowServiceLocator
 ├─ designsystem/     FlowColors/FlowBrushes/FlowType, FlowWordmark, PauseAdLayout, badges
 └─ util/             formatação pt-BR (durações, EPG, metadados)
:app-tv      androidx.tv.material3 + Compose for TV, foco D-pad
:app-mobile  Material 3, toque, Dock de vidro na base, Picture-in-Picture, layout adaptativo
web/         React + Vite + TypeScript (fora do Gradle): splash, login, home unificada com Dock,
             player com Pause Ad e página de parceiros. Veja web/README.md
```

O design system do `:core` usa só `compose.foundation` (sem Material), para servir ao `tv.material3`
e ao `material3` sem conflito de tema. Componentes interativos (botões da Tela de Pausa) são
**slots**: cada app injeta o botão com o foco (TV) ou o toque (Mobile) adequado.

## Fluxos principais

| Evento | O que acontece |
|---|---|
| Foco/toque numa aba do Dock | troca a aba (`Crossfade` na TV). Entrar em Canais sintoniza o canal em destaque; sair para outra aba para o ao vivo |
| Card de canal na Início | sintoniza o canal e abre a aba Canais |
| Usuário pausa (OK, Play/Pause, botão ⏸) | `PlayerEvent.UserPaused` → `PauseAdManager.nextAd()` → Tela de Pausa (registra `IMPRESSION`) |
| `✕ Fechar anúncio` / Voltar | retoma o vídeo na hora (`CLOSE`) |
| `▶` do mini-player / tecla Play | retoma o vídeo (`RESUME_FROM_PLAYER`) |
| Toque na pílula do parceiro (Mobile) | abre `partnerLink` (`PARTNER_CLICK`) |
| App em segundo plano, PiP | pausa técnica **sem** anúncio; posição salva em `watch_progress` |
| Todas as campanhas no limite por hora | pausa comum, sem anúncio |

## Foco D-pad (TV)

- O Dock recebe o foco inicial (aba ativa). ◀ ▶ percorrem as abas, e o item focado vira a aba ativa, como no Apple TV. Nas pontas, o foco não vaza para logo ou busca.
- ▼ sai do Dock para o conteúdo e restaura o último item focado da aba.
- ▲ na shelf mais alta de qualquer aba volta ao Dock, via `focusProperties { onExit }` no `focusGroup` do conteúdo.
- Voltar numa aba que não é a Início leva à Início.
- `TvFocusSurface`: escala 1.06x, borda branca e glow Vivid Magenta quando focado.
- Tela de Pausa: foco inicial em "✕ Fechar anúncio"; ▼/◀ vão para o ▶ do mini-player, ▲/▶ voltam ao ✕.
  O foco fica preso na tela, e o KeyUp "órfão" do OK que pausou é descartado (senão fecharia o anúncio na hora).
- `PlayerView` é não focável (`FOCUS_BLOCK_DESCENDANTS`), senão rouba o D-pad.

## Antes de produção (TODO)

- **Dados reais:** trocar `FakeMediaRepository` pela API de catálogo própria + EPG (XMLTV). As URLs de
  stream são públicas de teste, e os canais "ao vivo" usam um HLS VOD como placeholder.
- **Room de verdade:** adicionar `room-runtime`/`room-ktx` + KSP, anotar entidades/DAOs em `data/local`
  e trocar `InMemoryFlowDatabase` por `Room.databaseBuilder` no `FlowServiceLocator`.
- **Anúncios:** as campanhas de exemplo (incluindo a de Fanta Zero Açúcar) são **placeholders de layout**.
  Criativo, texto e uso de marca de terceiros precisam vir do anunciante, com autorização. Mantenha sempre
  o selo "Publicidade" (CONAR). Integre um ad server (VAST/VMAP) e envie `ad_events` em lote.
- **Domínio:** tudo deriva de `FlowDomains.BASE` = `flowplay.com.br` (`core/.../config/FlowDomains.kt`); parceiros em `flowplay.com.br/parceiros`. Mudar a extensão = mudar só essa constante (e o espelho `web/src/config/domains.ts`).
- **Marca:** o símbolo oficial (SVG 256x256) está em `core/res/drawable/ic_flow_symbol.xml` e nos ícones/banner dos apps; `FlowWordmark` combina o símbolo com o texto "FLOW PLAY" em Inter. A fonte "Liquid Display" dos títulos ainda é a Inter em negrito.
- DI com Hilt, DataStore no lugar de SharedPreferences, telas de Detalhes/Busca/Perfil, testes
  (`PauseAdManager` e o mapeamento de teclas da Tela de Pausa são bons candidatos a teste unitário).
