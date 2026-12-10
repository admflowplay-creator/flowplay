# Flow Play Web

Versão web do Flow Play (React 19 + Vite + TypeScript), com o mesmo design system e as mesmas regras do módulo `:core` dos apps Android.

## Rodar

```bash
cd web
npm install
npm run dev        # abre http://127.0.0.1:5173 no navegador
npm run build      # checa tipos e gera dist/
npm run preview    # serve o dist/ em http://127.0.0.1:4173
```

Requer Node 20 ou mais novo.

> A pasta do projeto está no OneDrive. O `node_modules` tem milhares de arquivos, então pause a sincronização ou exclua `web/node_modules` do OneDrive para ele não ficar subindo tudo. Por causa do OneDrive, o Vite usa polling para observar os arquivos (`vite.config.ts`); sem isso, algumas alterações não chegavam ao navegador.

## Backend (API)

O web consome a API FastAPI de `../backend` (veja o README de lá para subir com `uvicorn`). A base vem de `VITE_API_URL` (padrão `http://localhost:8000/api/v1`; exemplo em `.env.example`).

- **Login:** `POST /auth/login` com e-mail e senha (conta de teste `teste@flowplay.com.br` / `flowplay123`) ou `{guest: true}`. O token e a conta (nome, inicial, plano, status, revendedor) ficam na sessão do navegador, e todo pedido leva `Authorization: Bearer <token>`. Ao abrir o app com sessão salva, a conta é conferida em `GET /auth/me` (token recusado volta ao login).
- **Telas:** Início usa `GET /home`; Filmes, Séries e Minha Lista usam `GET /catalog` com tipo e hub; o modal de detalhes busca temporadas e episódios em `GET /catalog/{id}`; a busca chama `GET /catalog?q=` e `GET /channels?q=` com debounce de 300 ms; Canais usa `GET /channels?category=` (horários e progresso do servidor, recarregados a cada minuto) e a ★ favorita na conta (`PUT`/`DELETE /channels/{id}/favorite`).
- **Player:** com conta, a posição vai para `PUT /progress` a cada 15 s, ao pausar e ao sair (inclusive ao fechar a aba), e volta em "Continuar Assistindo".
- **Pause Ad:** cada pausa pede `GET /ads/pause?exclude_id=<última>`, registra a impressão em `POST /ads/events` (`platform: "web"`) e desenha o QR com o `qr_code_url` da API, que passa pelo contador de escaneamentos `/ads/r/{id}`. Fechar, voltar ao vídeo e clicar no parceiro também viram eventos. O limite de impressões por hora continua no navegador.
- **Sem API:** se o servidor não responder (rede, timeout de 8 s), aparece um aviso discreto e o app segue com os dados locais de demonstração: o login entra com uma sessão local, as telas mostram o catálogo embutido e o Pause Ad usa as campanhas locais. O cliente testa a API de novo a cada 30 s e recarrega os dados quando ela volta. As telas sempre abrem com os dados locais e trocam pelos da API assim que ela responde.

## Deploy no Firebase Hosting

O `firebase.json` desta pasta publica o `dist/` e reescreve toda rota para o `index.html`, para `/admin`, `/assistir/:id` e as outras rotas abrirem ao recarregar a página. Os arquivos de `/assets` (com hash no nome) ficam em cache por 1 ano; o HTML não fica em cache, para um deploy novo valer na hora.

```bash
npm install -g firebase-tools
firebase login
cd web
cp .env.production.example .env.production   # ajuste VITE_API_URL para a URL do Render + /api/v1
npm run build
firebase deploy --only hosting --project SEU-PROJETO
```

`VITE_API_URL` entra no build (não é lida em tempo de execução): mudou a URL da API, gere o build de novo. No Render, `CORS_ORIGINS` precisa conter `https://SEU-PROJETO.web.app` e `https://SEU-PROJETO.firebaseapp.com`.

## Rotas

| Rota | Tela |
|---|---|
| `/` | Splash animada (pula com qualquer tecla ou clique) |
| `/entrar` | Login (demonstração) e acesso de convidado |
| `/inicio` | Início (Home unificada): carrossel "Em Alta" com 5 destaques, hubs de plataformas com filtro, Continuar Assistindo, Canais ao vivo • Agora na TV, Filmes Recentes, Séries em Destaque e Minha Lista |
| `/filmes`, `/series`, `/minha-lista` | Grade de pôsteres da aba, com filtro por plataforma |
| `/canais` | Ao vivo / TV Guide: player ativo (~45% da tela), pílulas de categoria e grade "Agora na TV". `?canal=<id>` abre num canal |
| `/assistir/:id` | Player (HLS via hls.js, MP4 nativo). `?inicio=1` começa do início |
| `/parceiros` | Landing "Seja um Revendedor ou Anuncie", destino do QR do Pause Ad |
| `/creditos` | Créditos e licenças das imagens e do vídeo de demonstração |

As abas e `/assistir` exigem sessão; sem ela vão para `/entrar` e voltam depois.

## Estrutura

```
src/
  data/        modelos (espelho do :core), catálogo simulado, formatação,
               armazenamento local (o "Room" da web) e PauseAdManager
  components/  marca (símbolo oficial, wordmark, ondas), AppShell (barra + Dock
               + rodapé + modal de detalhes), Dock, trilhos, cards, pílulas,
               LivePlayer (topo da aba Canais), DetailsDialog (+ Detalhes), Artwork
  hooks/       useSpatialNav (navegação D-pad/setas), relógio, armazenamento
  data/media-credits.json  autor, licença e fonte de cada imagem de public/media
  pages/       Splash, Login, Home (Início), Catalog (Filmes/Séries/Minha Lista),
               Channels (Canais), Watch + PauseAdOverlay, Partners, Credits
  styles/      tokens.css (paleta, degradês, vidro) e global.css
```

## Comportamentos

- **Barra superior e Dock:** não há mais modos separados. À esquerda fica o logo FLOW PLAY com "NEXUS FLOW DIVISION"; à direita, busca, avatar e relógio. No centro, o Dock de vidro fosco (`rgba(24,22,32,.65)`, `blur(24px)`) com Início • Filmes • Séries • Canais • Minha Lista; a aba ativa ganha a pílula Sunset → Magenta, que desliza entre os itens. Telas médias mostram só os ícones (menos na aba ativa); no celular o Dock vira a barra inferior flutuante.
- **Busca (🔍 ou tecla `/`):** overlay em tela cheia com busca em tempo real, sem diferenciar acentos, em filmes e séries (nome, gênero, tags, plataforma) e canais ao vivo (nome, categoria, programa atual), com os resultados em "Filmes & Séries" e "Canais ao vivo". Sem texto, mostra buscas populares. `↓` sai do campo para os resultados, as setas andam entre eles e `↑` na primeira fileira volta ao campo; `Esc` fecha. Um título abre o modal de detalhes; um canal abre a aba Canais tocando ele.
- **Perfil e conta (avatar):** o avatar mostra a inicial do nome (ou do e-mail) da sessão; "C" só no modo Convidado. Clicar abre um drawer de vidro à direita (folha inferior no celular) com a conta ativa, a assinatura e o provedor (dados de demonstração), a aba inicial do app ("Início" ou "Canais", salva no navegador e usada pela splash e pelo login), o atalho "Programa de Parceiros & Revenda" e "Sair da conta", que volta ao login. No modo Convidado, a assinatura dá lugar a "Entrar na conta".
- **D-pad / setas:** no Dock, `←`/`→` trocam de aba (o foco segue a seleção, como no tvOS) e `↓` entra no conteúdo (no botão principal da página). No conteúdo, `↑`/`↓` pulam para a fileira de cima ou de baixo no item mais próximo, `←`/`→` andam na fileira, e `↑` na primeira fileira volta ao Dock.
- **Carrossel do hero:** 5 destaques com selo ("🔥 EM ALTA #1", "★ 9.4 • MAIS BEM AVALIADO", "RECÉM-ADICIONADO") e crossfade a cada 15 s. A pílula ativa mostra o progresso do slide: a própria animação da barra é o relógio. Setas ‹ › e `←`/`→` com o foco no hero; no celular, deslizar troca o slide. A rotação pausa com o mouse em cima, com foco de teclado no hero, com o modal aberto, com o som ligado, com a aba oculta ou com o hero fora da tela. A prévia em vídeo começa sem som 1,5 s depois de o slide ficar ativo, por cima do backdrop, e tem botão de som no canto inferior direito.
- **Hubs de plataformas:** 6 cards (Netflix, Prime Video, Max, Disney+, Apple TV+, Globoplay) com o nome em texto branco, por cima do Warm Slate. Os logotipos oficiais exigem licença. Clicar filtra todos os trilhos abaixo, e o chip "✕ Limpar filtro" volta ao catálogo completo.
- **Prévia expandida nos cards:** após 650 ms de hover (ou de foco por teclado/D-pad), o pôster cresce 1.15x com uma mini-prévia sem som, carregada só nesse card e destruída ao sair. Ela traz ▶, + ou ✓ (Minha Lista) e ⌄ (detalhes), além de tipo, classificação, duração ou temporadas e gêneros. A prévia é desenhada num portal, porque a fileira com `overflow-x` cortaria o card. Com o foco no card, `↓` entra nas ações e `↑`/`Esc` volta. No toque, não há hover: tocar abre direto o modal.
- **Modal de detalhes:** abre na própria Home, sem trocar de rota, e devolve a rolagem ao mesmo ponto ao fechar (✕, clique fora ou `Esc`). Tem prévia, ▶ Assistir, + Minha Lista, sinopse, elenco, gêneros e plataforma. Em séries, há seletor de temporada e a lista de episódios, cada um tocável direto (`/assistir/<série>-t1e3`). No celular, vira uma folha inferior.
- **Minha Lista:** fica salva no navegador (`myListStore`) e é atualizada pelo + do card, do modal e do hero.
- **Canais ao vivo na Início:** cards 16:9 com número do canal, logo, programa atual, selo ● AO VIVO e barra de progresso; escolher um abre a aba Canais nesse canal e na categoria dele.
- **Aba Canais:** o player ao vivo mostra a foto do canal até o vídeo começar, "● AO VIVO  TV GLOBO HD • Canal 005", o programa ("Jornal Nacional • Ao Vivo"), horário com progresso, "A seguir: Novela das Nove – HH:MM" e as ações ⏯, Tela Cheia, Áudio / Legendas e Assistir do início. As pílulas (Favoritos, Canais Abertos, Esportes, Filmes, Séries & Variedades, Notícias, Documentários) trocam a grade "Agora na TV"; clicar num card troca o canal do player. Pausar abre o Pause Ad imersivo na tela toda, com o próprio vídeo encolhido no mini-player (sem recarregar o stream).
- **Foco por teclado:** cards crescem 1.06x com borda neon Sunset → Magenta, e as pílulas de grupo ganham preenchimento Kinetic.
- **Player:** HLS via hls.js (stream de teste da Mux). Enquanto o vídeo carrega, aparece o backdrop do título com um indicador de carregamento, sem tela preta.
  - **Atalhos:** `Espaço`/`K` pausa e continua, `←`/`→` voltam e avançam 10 s, `F` alterna a tela cheia, `M` o som e `Esc` volta. Se o player foi aberto direto pelo link, `Esc` vai para `/inicio`.
  - **Áudio/Legendas:** o botão ao lado da tela cheia lista as faixas de áudio do stream e as legendas, incluindo a de demonstração.
  - **HUD:** com o vídeo tocando, o cabeçalho, a barra de controles e o cursor somem após 3 s sem mouse, toque ou tecla, em janela ou em tela cheia. Pausado ou com o menu aberto, o HUD fica visível.
  - **Tela cheia:** é aplicada no container externo do player, então o `<video>` e o hls.js não são recriados.
  - **Progresso:** o progresso de VOD é salvo a cada 5 s e ao sair, e aparece em "Continuar Assistindo".
- **Pause Ad:** só entra quando o usuário pausa (não em buffering nem no fim do vídeo). O próprio `<video>` encolhe até o mini-player do canto inferior esquerdo, sem recarregar. O foco inicial fica em "✕ Fechar anúncio"; `Esc` fecha e `K` ou a tecla de mídia continuam. A pílula do parceiro abre o link com UTM.
- **Regras do anúncio:** cada pausa sorteia, de forma uniforme, uma campanha diferente da última exibida. A última fica no `sessionStorage`, então nem recarregar a página repete o criativo. O limite é de 6 impressões por hora por campanha, e os eventos `impression`, `close`, `resume_from_player` e `partner_click` são gravados localmente. O mini-player tem uma pílula escura atrás do contador de tempo.
- **Layout do anúncio:** no celular em pé, o parceiro fica empilhado acima do mini-player. No celular deitado, o texto é compactado.

## O que é simulado (TODO para produção)

- **Login:** não existe backend. Qualquer e-mail válido com senha de 6+ caracteres entra, e a senha não é guardada. Troque o `signIn` em `pages/Login.tsx` pela API de contas.
- **Plataformas e notas:** a plataforma de cada título, as notas e os selos são dados de demonstração. Os episódios (títulos e sinopses) são gerados para a demonstração, e as prévias usam os HLS de teste da Mux, não trailers.
- **Dados do catálogo:** catálogo, EPG e streams vêm de `data/catalog.ts`. Todos os canais "ao vivo" usam o mesmo HLS VOD de teste (Tears of Steel, Blender Foundation, CC BY 3.0, servido pela Mux). A prévia começa num ponto proporcional ao tempo decorrido do programa. As legendas são uma faixa de demonstração (`public/media/legendas-demo.vtt`); em produção vêm do sinal do canal.
- **Progresso, favoritos e eventos:** ficam no `localStorage` (`data/storage.ts`). Em produção vêm da API do perfil, e os eventos vão em lote ao ad server.
- **Formulário de parceiros:** não envia nada; falta ligar ao CRM ou endpoint de leads (TODO em `pages/Partners.tsx`). O texto comercial da página precisa de revisão do time comercial.
- **Campanhas:** a da Fanta é placeholder de layout. Para ir ao ar, o criativo e o uso da marca precisam vir do anunciante, com autorização.
- **Artes:** as imagens de `public/media` são fotos do Wikimedia Commons (domínio público, CC0 ou CC BY/BY-SA, com créditos em `/creditos`). Elas não são artes dos títulos; troque pelos pôsteres e backdrops licenciados do catálogo. Se uma imagem faltar, o card usa o degradê da marca. Os logos dos canais são tipográficos: as marcas oficiais exigem licença das emissoras. A fonte "Liquid Display" dos títulos ainda é a Inter Black.
- **Domínio:** tudo deriva de `BASE` em `src/config/domains.ts` (`flowplay.com.br`), espelho do `FlowDomains.kt` do `:core`.
