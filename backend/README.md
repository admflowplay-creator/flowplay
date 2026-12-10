# Flow Play API (backend MVP)

Uma Divisão Nexus Flow. API REST em **FastAPI + SQLModel (SQLite) + JWT (PyJWT, senhas com Passlib)** para os apps Web, Android TV e Android Mobile.

## Rodar local

```bash
cd backend
python -m venv .venv
.venv\Scripts\activate          # Windows  (Linux/macOS: source .venv/bin/activate)
pip install -r requirements.txt
set JWT_SECRET=troque-isto       # Linux/macOS: export JWT_SECRET=troque-isto
set ADMIN_TOKEN=troque-isto-tambem
uvicorn app.main:app --reload --port 8000
```

- Documentação interativa: http://localhost:8000/docs
- Na primeira inicialização o banco (`flowplay.db`) é criado e populado: revendedor **Nexus Flow Oficial**, usuário **teste@flowplay.com.br / flowplay123** (Flow Play Premium • ativo), 13 títulos (6 filmes, 7 séries com 60 episódios), 6 hubs, 52 canais nas categorias da aba Canais e 4 campanhas de Pause Ad.
- Para recomeçar do zero, apague `flowplay.db`.

Testes: `pip install -r requirements-dev.txt && pytest`. A suíte roda duas vezes: no modo SQLite e, num subprocesso, no modo Firestore contra um Firestore falso em memória (`tests/fake_firestore.py`), sem precisar de credencial.

## Produção: Render (API) + Cloud Firestore (banco)

**Banco híbrido.** Sem credencial do Firebase, a API usa o SQLite (`DATABASE_URL`), como no desenvolvimento. Com `FIREBASE_CREDENTIALS_JSON` (o conteúdo do JSON da conta de serviço, ou o mesmo JSON em base64) ou `FIREBASE_CREDENTIALS_PATH` (caminho do arquivo), o **Cloud Firestore passa a ser o banco**:

- Coleções: `resellers`, `users`, `media_items`, `episodes`, `live_channels`, `favorite_channels`, `progress`, `pause_ads`, `ad_events`. O id do documento é o id do registro (`duna2`, `globo`, `12`...); favoritos usam `<usuário>__<canal>`.
- **Seed:** roda só se `resellers` estiver vazia (primeiro deploy). Depois disso, nada é sobrescrito.
- **Cache (cota Spark):** no boot, a API lê as coleções uma vez e monta um cache SQLite local (arquivo temporário, recriado a cada inicialização; nunca o `DATABASE_URL`). Catálogo, busca, Home, canais e login leem só do cache, então navegar não gasta leituras do Firestore. `ad_events` não é carregada inteira: no boot, contagens agregadas (`count()`, 1 leitura a cada 1000 eventos) por campanha e plataforma viram a base das métricas do painel.
- **Escrita (write-through):** cada operação que grava (importação M3U, edição no `/admin`, progresso, favoritos, eventos de anúncio) envia ao Firestore os documentos alterados antes de confirmar. Se o Firestore recusar, a operação falha e o cache volta ao estado anterior. Assim o cache só muda junto com o Firestore.
- **Uma instância só:** o cache é por processo. No Render Free há uma instância; não escale para várias sem trocar o cache por leitura direta.
- **Custo por dia (Spark: 50 mil leituras, 20 mil gravações):** cada boot lê todos os documentos uma vez (com o seed, ~200). O progresso é 1 gravação a cada 15 s por pessoa assistindo (~240 por hora) e cada evento de anúncio é 1 gravação. Uma lista M3U grava 1 documento por entrada nova ou alterada (mais a série de cada episódio), então uma lista de 30 mil entradas sozinha estoura a cota diária de gravações.

**Render (plano Free, 512 MB).** O `render.yaml` na raiz do repositório cria o serviço (Render > New > Blueprint): build `pip install -r requirements.txt`, start `uvicorn` em `$PORT`, health check em `/health`. `JWT_SECRET` e `ADMIN_TOKEN` são gerados pelo Render (a chave do painel fica em Environment). Preencha:

| Variável | Valor |
|---|---|
| `FIREBASE_CREDENTIALS_JSON` | Firebase Console > Configurações do projeto > Contas de serviço > Gerar nova chave privada; cole o conteúdo do JSON |
| `CORS_ORIGINS` | `https://SEU-PROJETO.web.app,https://SEU-PROJETO.firebaseapp.com` (e o domínio próprio, se houver) |
| `PUBLIC_API_URL` | `https://flowplay-api.onrender.com` (a URL do serviço) |
| `MEDIA_BASE_URL` | `https://SEU-PROJETO.web.app` (as imagens `/media/*.jpg` ficam no Hosting; os apps Android precisam da URL completa) |

**Hibernação.** O Render Free dorme após 15 min sem tráfego, e a primeira requisição depois disso leva de 30 a 60 s (o boot também recarrega o cache do Firestore). `GET /health` é público, não toca no banco e aceita `HEAD`: aponte um monitor de uptime (UptimeRobot, cron-job.org) para `https://flowplay-api.onrender.com/health` a cada 10 min. Resposta: `{"status": "ok", "db": "firestore"}` (ou `"sqlite"`).

> O disco do Render Free é apagado a cada deploy e reinício: sem Firestore, o SQLite volta ao seed. Em produção, configure o Firestore.

## Docker

```bash
docker build -t flowplay-api backend
docker run -p 8000:8000 -v flowplay-data:/data -e JWT_SECRET=... -e ADMIN_TOKEN=... flowplay-api
```

## Configuração (variáveis de ambiente)

| Variável | Padrão | Uso |
|---|---|---|
| `JWT_SECRET` | aleatório por processo (com aviso) | Assinatura dos tokens. **Obrigatório em produção**; sem ele os tokens caem a cada reinício |
| `JWT_EXPIRES_MINUTES` | `10080` (7 dias) | Validade do token |
| `ADMIN_TOKEN` | `flowplay-admin-2026` (só dev, com aviso no log) | Valor do header `X-Admin-Token` de `/api/v1/admin/*` e chave do painel web `/admin`. **Troque em produção.** |
| `DATABASE_URL` | `sqlite:///./flowplay.db` | Banco quando o Firestore não está configurado |
| `FIREBASE_CREDENTIALS_JSON` | vazio | JSON da conta de serviço do Firebase (texto ou base64). Ativa o Firestore |
| `FIREBASE_CREDENTIALS_PATH` | vazio | Alternativa: caminho do arquivo JSON da conta de serviço |
| `FIRESTORE_CACHE_URL` | `sqlite:///<pasta temporária>/flowplay-firestore-cache.db` | Cache local do modo Firestore (recriado a cada boot) |
| `CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | Origens web liberadas (separadas por vírgula). Apps Android nativos não usam CORS |
| `MEDIA_BASE_URL` | vazio | Prefixo das imagens relativas (`/media/x.jpg`). Vazio: o web resolve no próprio host; nos apps, use a URL de onde as imagens são servidas |
| `PUBLIC_API_URL` | `http://localhost:8000` | Base do link rastreável do QR Code |
| `M3U_BATCH_SIZE` | `500` | Entradas M3U gravadas por lote na importação |
| `M3U_MAX_BYTES` | `10485760` (10 MB) | Tamanho máximo de uma lista M3U |
| `TIMEZONE` | `America/Sao_Paulo` | Fuso da grade ao vivo |
| `SEED_USER_EMAIL` / `SEED_USER_PASSWORD` | `teste@flowplay.com.br` / `flowplay123` | Usuário de teste criado no seed |

## Endpoints (`/api/v1`)

O token vai em `Authorization: Bearer <token>`. Sem token, catálogo, canais e anúncios funcionam como acesso anônimo.

| Método e rota | O que faz |
|---|---|
| `POST /auth/login` | `{email, password}` ou `{guest: true}` → `{access_token, user: {name, email, initial, plan_name, plan_status, reseller_name, …}}`. Convidado recebe inicial "C" |
| `GET /auth/me` | Conta do token (só usuário logado) |
| `GET /home` | `{hero_trending, studio_hubs, continue_watching, live_now, recent_movies, featured_series}` |
| `GET /catalog` | Filtros `?type=movie\|series`, `?hub=netflix\|prime\|max\|disney\|appletv\|globoplay`, `?q=` (sem acentos: título, gênero, elenco, plataforma), `?limit&offset` |
| `GET /catalog/{id}` | Detalhe; séries trazem `seasons[].episodes[]` (ids `ruptura-t1e3`) |
| `GET /channels` | `?category=` (id ou nome: favoritos, abertos, esportes, filmes, series, noticias, docs), `?q=`. Inclui as categorias com contagem e, por canal, `current_program` com início, fim, `progress` e minutos restantes calculados na hora, e `next_program` |
| `PUT/DELETE /channels/{id}/favorite` | Favoritar canal (usuário logado) |
| `PUT /progress` | `{media_id, episode_id?, position_s, duration_s}`: alimenta "Continuar assistindo" |
| `GET /ads/pause` | `?exclude_id=` (não repete a anterior) e `?platform=web\|android_tv\|android_mobile`. Sorteia uma campanha ativa da rede ou do revendedor do usuário |
| `GET /ads/r/{id}` | Destino do QR Code: registra o evento `scan` e redireciona para a campanha (com UTM) |
| `POST /ads/events` | `{ad_id, event_type: impression\|scan\|click\|close\|resume, platform}` |
| `POST /admin/import-m3u` | `X-Admin-Token` + multipart com `file` (.m3u) **ou** `url` (form). Cria/atualiza canais, filmes e séries |

### Painel administrativo (`/api/v1/admin/*`, header `X-Admin-Token`)

| Rota | Descrição |
|---|---|
| `GET /admin/stats` | Usuários ativos/inativos, revendedores ativos, filmes, séries, canais, impressões, scans, CTR (%), top 5 e ranking das campanhas, e totais por plataforma (web, android_tv, android_mobile) |
| `GET /admin/users?q=&reseller_id=&plan_status=` | Lista com busca em nome/e-mail. `plan_status` aceita `ativo`, `expirado` (calculado), `suspenso`, `cancelado` |
| `POST /admin/users` | Cria (senha com hash PBKDF2). E-mail repetido → 409 |
| `PATCH /admin/users/{id}` | Edita dados; `renew_days` (30, 90 ou 365) soma a partir de hoje ou do vencimento, o que for mais tarde; `plan_status` ativa/suspende; `password` redefine a senha |
| `DELETE /admin/users/{id}` | Remove o usuário, o progresso e os favoritos (eventos de anúncio ficam anônimos) |
| `GET / POST /admin/resellers`, `PATCH /admin/resellers/{id}` | Revendedores com contagem de clientes; slug único (409) |
| `GET / POST /admin/ads`, `PATCH / DELETE /admin/ads/{id}` | Campanhas ativas e inativas com `metrics` (impressões, scans, cliques, CTR). Excluir apaga os eventos da campanha |
| `GET /admin/catalog?type=&q=&hub=&trending=` | Filmes e séries. `PATCH` edita título, hub, gêneros, ano, selo, sinopse e `is_trending` (entra no fim do “Em Alta”); `DELETE` remove com episódios e progresso |
| `GET /admin/channels?q=&category=` | Canais. `PATCH` edita nome, número, categoria, programa e horário, posição na Home; `DELETE` remove (e dos favoritos) |

O painel web fica em `http://127.0.0.1:5173/admin` e guarda a chave só no `sessionStorage` da aba.

### Grade ao vivo

Cada canal guarda o horário diário do programa atual (ex.: Jornal Nacional 20:30–21:30). Dentro dessa faixa o horário é o real; fora dela, a demonstração repete o bloco em ciclo, para todo canal ter sempre um programa no ar com progresso coerente. Com um EPG real, troque `LiveChannel.program_*` por uma tabela de programação.

### Importação M3U

- Episódio de série: título com `S01E02`, `T1 E2` ou `1x02` (a série é criada a partir do nome antes do código).
- Filme: `group-title` com filme/movie/vod/cinema/lançamento, ou URL com `/movie/`. Ano entre parênteses no fim do título é aproveitado.
- O resto vira canal ao vivo: `tvg-chno` vira o número do canal (senão, o próximo livre), `tvg-logo` o logo, e o `group-title` é mapeado para as categorias da aba Canais.
- Reimportar a mesma lista atualiza pelo `stream_url`, sem duplicar. Limite: 10 MB (`M3U_MAX_BYTES`). A URL é baixada pelo servidor: deixe o admin só em rede confiável.
- **Streaming:** o arquivo enviado e a lista baixada por URL são lidos linha a linha (blocos de 64 KB) e gravados em lotes de `M3U_BATCH_SIZE` entradas; cada lote é confirmado e sai da memória antes do próximo. O uso de memória não cresce com o tamanho da lista. Se a importação falhar no meio, os lotes anteriores ficam gravados (reimportar a lista completa termina o trabalho, sem duplicar).
- Linhas em UTF-8 ou Latin-1 (decidido linha a linha). O relatório traz no máximo 50 avisos; o total fica em `warnings_total`.

## O que é demonstração

- Streams são os vídeos públicos de teste da Mux; imagens apontam para `/media/*.jpg` do app web.
- Assinatura, plano e validade são dados do seed. Não há cadastro, troca de senha nem cobrança.
- As campanhas de Pause Ad do seed são de marcas próprias (Flow Play / Nexus). Campanhas de terceiros só com criativo e autorização do anunciante.
- O limite de frequência dos anúncios por hora continua nos clientes.
