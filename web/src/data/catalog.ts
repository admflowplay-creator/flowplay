// Catálogo simulado (espelho do FakeMediaRepository do :core).
// Em produção: API de catálogo própria e EPG do provedor de TV.
// Imagens: placeholders de licença livre em /public/media (créditos em media-credits.json e na rota /creditos).
import { favoritesStore, myListStore, progressStore } from './storage'
import type { ChannelGroup, ContentSource, ContentType, EpgProgram, Provider, ProviderId, Season, VideoItem } from './types'

/** Streams públicos de teste. Troque pelas URLs reais dos canais/VOD. */
export const SampleStreams = {
  VOD_HLS: 'https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8',
  VOD_MP4: 'https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4',
  /**
   * Placeholder dos canais "ao vivo" (Tears of Steel, Blender Foundation, CC BY 3.0; é um HLS VOD
   * limpo, sem marcações técnicas na imagem). O LivePlayer começa num ponto proporcional ao
   * tempo decorrido do programa, depois da abertura, para simular uma transmissão em andamento.
   */
  LIVE_PLACEHOLDER: 'https://test-streams.mux.dev/tos_ismc/main.m3u8',
}

/** Legenda de demonstração (o stream de teste não traz legendas). */
export const DEMO_SUBTITLES = '/media/legendas-demo.vtt'

const media = (key: string) => `/media/${key}.jpg`

const MIN = 60_000
const NOW = Date.now()

function program(title: string, subtitle: string | undefined, startedMinAgo: number, lengthMin: number): EpgProgram {
  return { title, subtitle, startMs: NOW - startedMinAgo * MIN, endMs: NOW + (lengthMin - startedMinAgo) * MIN }
}

interface ChannelOpts {
  free?: boolean
  next?: string
  image?: string
}

function channel(id: string, title: string, channelNumber: number, current: EpgProgram, opts: ChannelOpts = {}): VideoItem {
  return {
    id,
    title,
    type: 'live',
    source: 'broadcast',
    streamUrl: SampleStreams.LIVE_PLACEHOLDER,
    backdropUrl: opts.image,
    durationMs: 0,
    progressMs: 0,
    channelNumber,
    isFreeSignal: opts.free,
    currentProgram: current,
    nextProgram: { title: opts.next ?? 'A seguir', startMs: current.endMs, endMs: current.endMs + 60 * MIN },
  }
}

function fillers(prefix: string, names: string[], first: number, programTitle: string, image: string, free = false) {
  return names.map((name, i) =>
    channel(`${prefix}-${i}`, name, first + i, program(programTitle, name, 10 + i * 3, 90), { free, image }),
  )
}

interface VodOpts {
  progressMin?: number
  subtitle?: string
  backdrop?: string
  poster?: string
  year?: number
  genre?: string
  description?: string
  provider?: ProviderId
  rating?: number
  tags?: string[]
  cast?: string[]
  age?: string
  quality?: string[]
  badge?: string
  preview?: string
  seasons?: number
}

function vod(id: string, title: string, type: ContentType, source: ContentSource, durationMin: number, o: VodOpts = {}): VideoItem {
  return {
    id,
    title,
    subtitle: o.subtitle,
    type,
    source,
    streamUrl: SampleStreams.VOD_HLS,
    durationMs: durationMin * MIN,
    progressMs: (o.progressMin ?? 0) * MIN,
    backdropUrl: o.backdrop && media(o.backdrop),
    posterUrl: o.poster && media(o.poster),
    year: o.year,
    genre: o.genre ?? o.tags?.[0],
    description: o.description,
    provider: o.provider,
    rating: o.rating,
    tags: o.tags,
    cast: o.cast,
    ageRating: o.age,
    qualityBadges: o.quality,
    badge: o.badge,
    previewUrl: o.preview ?? (id.length % 2 ? PREVIEWS[0] : PREVIEWS[1]),
    seasons: o.seasons ? makeSeasons(id, o.seasons) : undefined,
  }
}

// ---------- Plataformas (hubs). Nomes tipográficos: as marcas oficiais exigem licença de cada empresa.
export const providers: Provider[] = [
  { id: 'netflix', name: 'Netflix' },
  { id: 'prime', name: 'Prime Video' },
  { id: 'max', name: 'Max' },
  { id: 'disney', name: 'Disney+' },
  { id: 'appletv', name: 'Apple TV+' },
  { id: 'globoplay', name: 'Globoplay' },
]

/** Prévias em vídeo (HLS de teste, CC BY, Blender Foundation). Troque pelos trailers licenciados. */
export const PREVIEWS = [
  'https://test-streams.mux.dev/tos_ismc/main.m3u8',
  'https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8',
]
/** Ponto de início das prévias (pula aberturas e créditos). */
export const PREVIEW_START_S = 120

// ---------- Episódios (gerados de forma determinística para a demonstração)
const EP_TITLES = [
  'O Começo', 'Linha de Frente', 'Sinais', 'Ponto Cego', 'A Travessia', 'Contagem Regressiva',
  'Ecos', 'Sob Pressão', 'Fora do Mapa', 'O Outro Lado', 'Ponto de Ruptura', 'Última Chamada',
]
const EP_SYNOPSES = [
  'Uma decisão tomada às pressas muda o rumo de todos.',
  'Velhas alianças são postas à prova quando um segredo vem à tona.',
  'Uma pista inesperada leva o grupo a um lugar que ninguém queria revisitar.',
  'O preço de seguir em frente fica mais alto do que o previsto.',
  'Entre a dúvida e o dever, alguém precisa escolher um lado.',
  'Uma noite longa termina com uma revelação que ninguém esperava.',
]
const EP_THUMBS = [
  'cw-ep4', 'cw-interestelar', 'cw-cosmos', 'cw-retorno', 'live-multishow', 'live-telecine',
  'group-docs', 'group-noticias', 'hero-rauls', 'hero-tlou', 'hero-duna2', 'live-globo',
]

function hash(s: string) {
  let h = 0
  for (let i = 0; i < s.length; i++) h = (Math.imul(31, h) + s.charCodeAt(i)) | 0
  return h & 0x7fffffff
}

function makeSeasons(seriesId: string, count: number): Season[] {
  const h = hash(seriesId)
  return Array.from({ length: count }, (_, si) => ({
    number: si + 1,
    episodes: Array.from({ length: 6 }, (_, ei) => {
      const k = h + si * 6 + ei
      return {
        id: `${seriesId}-t${si + 1}e${ei + 1}`,
        season: si + 1,
        number: ei + 1,
        title: EP_TITLES[k % EP_TITLES.length],
        synopsis: EP_SYNOPSES[(k * 7) % EP_SYNOPSES.length],
        durationMs: (42 + ((k * 13) % 17)) * MIN,
        thumbUrl: media(EP_THUMBS[k % EP_THUMBS.length]),
      }
    }),
  }))
}

// ---------- Catálogo (filmes e séries)
const Q = ['4K', 'HDR']

const ultimoHorizonte = vod('ultimo-horizonte', 'O Último Horizonte', 'movie', 'streaming', 134, {
  backdrop: 'hero-horizonte', poster: 'poster-horizonte', year: 2026, rating: 9.1, age: '14', quality: Q,
  provider: 'netflix', badge: '🔥 EM ALTA #1', preview: PREVIEWS[0],
  tags: ['Ficção científica', 'Aventura', 'Drama'],
  description: 'Uma missão solitária atravessa os limites do espaço conhecido em busca de respostas sobre o futuro da humanidade.',
})
const rauls = vod('rauls', 'Rauls', 'series', 'streaming', 0, {
  backdrop: 'hero-rauls', poster: 'poster-rauls', year: 2026, rating: 8.6, age: '16', quality: Q, seasons: 1,
  provider: 'globoplay', badge: 'RECÉM-ADICIONADO', preview: PREVIEWS[1],
  tags: ['Drama', 'Comédia', 'Música'],
  description: 'Entre o trânsito de São Paulo e as noites de estúdio, Raul tenta transformar uma última chance em uma carreira inteira.',
})
const duna2 = vod('duna2', 'Duna: Parte Dois', 'movie', 'streaming', 166, {
  backdrop: 'hero-duna2', poster: 'poster-duna2', year: 2024, rating: 9.4, age: '14', quality: Q,
  provider: 'max', badge: '★ 9.4 • MAIS BEM AVALIADO', preview: PREVIEWS[0],
  tags: ['Ficção científica', 'Aventura', 'Épico'],
  cast: ['Timothée Chalamet', 'Zendaya', 'Rebecca Ferguson', 'Austin Butler'],
  description: 'Paul Atreides se une aos Fremen em uma jornada de vingança enquanto tenta evitar um futuro terrível que só ele pode prever.',
})
const ruptura = vod('ruptura', 'Ruptura', 'series', 'streaming', 0, {
  backdrop: 'hero-ruptura', poster: 'poster-ruptura', year: 2025, rating: 8.9, age: '16', quality: Q, seasons: 2,
  provider: 'appletv', badge: '🔥 EM ALTA #2', preview: PREVIEWS[1],
  tags: ['Suspense', 'Drama', 'Mistério'],
  cast: ['Adam Scott', 'Britt Lower', 'Patricia Arquette', 'John Turturro'],
  description: 'Funcionários de uma empresa misteriosa passam por um procedimento que separa as memórias do trabalho das da vida pessoal.',
})
const tlou = vod('tlou', 'The Last of Us', 'series', 'streaming', 0, {
  backdrop: 'hero-tlou', poster: 'poster-tlou', year: 2025, rating: 8.8, age: '18', quality: Q, seasons: 2,
  provider: 'max', badge: 'RECÉM-ADICIONADO', preview: PREVIEWS[0],
  tags: ['Drama', 'Ação', 'Pós-apocalíptico'],
  cast: ['Pedro Pascal', 'Bella Ramsey'],
  description: 'Vinte anos após o colapso da civilização, Joel precisa atravessar um país devastado com Ellie, uma adolescente que pode ser a chave para a sobrevivência.',
})

/** Carrossel do hero ("Em alta • Mais bem avaliados • Recentes"). */
export const heroSlides = [ultimoHorizonte, rauls, duna2, ruptura, tlou]
/** Compatibilidade: primeiro slide. */
export const hero = ultimoHorizonte

const sampleContinue = [
  vod('ep4', 'Episódio 4', 'episode', 'streaming', 50, { progressMin: 18, subtitle: 'Temporada 1', backdrop: 'cw-ep4' }),
  vod('interestelar', 'Interestelar', 'movie', 'streaming', 169, { progressMin: 72, backdrop: 'cw-interestelar', poster: 'poster-interestelar', provider: 'prime' }),
  vod('cosmos', 'Documentário: Cosmos', 'documentary', 'streaming', 55, { progressMin: 30, backdrop: 'cw-cosmos' }),
  vod('retorno', 'Retorno a Marte', 'movie', 'streaming', 118, {
    progressMin: 20, backdrop: 'cw-retorno', poster: 'poster-retorno', provider: 'disney', year: 2025, rating: 7.8, age: '12',
    tags: ['Ficção científica', 'Drama'], description: 'Uma tripulação volta ao planeta vermelho para entender por que a primeira base foi abandonada.',
  }),
]

const succession = vod('succession', 'Succession', 'series', 'streaming', 0, {
  poster: 'poster-succession', provider: 'max', year: 2023, rating: 8.9, age: '16', seasons: 2, tags: ['Drama', 'Sátira'],
  cast: ['Brian Cox', 'Jeremy Strong', 'Sarah Snook', 'Kieran Culkin'],
  description: 'Os herdeiros de um conglomerado de mídia disputam o controle da empresa enquanto o patriarca se recusa a sair de cena.',
})
const br2049 = vod('br2049', 'Blade Runner 2049', 'movie', 'streaming', 164, {
  poster: 'poster-br2049', provider: 'netflix', year: 2017, rating: 8.7, age: '14', quality: Q, tags: ['Ficção científica', 'Neo-noir'],
  cast: ['Ryan Gosling', 'Harrison Ford', 'Ana de Armas'],
  description: 'Um novo blade runner descobre um segredo enterrado há décadas que pode mergulhar o que resta da sociedade no caos.',
})
const oppenheimer = vod('oppenheimer', 'Oppenheimer', 'movie', 'streaming', 180, {
  poster: 'poster-oppenheimer', provider: 'prime', year: 2023, rating: 9.0, age: '16', quality: Q, tags: ['Drama', 'Histórico', 'Biografia'],
  cast: ['Cillian Murphy', 'Emily Blunt', 'Robert Downey Jr.'],
  description: 'A história do físico que liderou o projeto que mudou o século XX e do peso que carregou depois.',
})
const interestelarLista = vod('interestelar-lista', 'Interestelar', 'movie', 'streaming', 169, {
  poster: 'poster-interestelar', backdrop: 'cw-interestelar', provider: 'prime', year: 2014, rating: 9.2, age: '10', quality: Q,
  tags: ['Ficção científica', 'Drama', 'Aventura'], cast: ['Matthew McConaughey', 'Anne Hathaway', 'Jessica Chastain'],
  description: 'Com a Terra à beira do colapso, um grupo de exploradores atravessa um buraco de minhoca em busca de um novo lar.',
})
const estacaoOrbita = vod('estacao-orbita', 'Estação Órbita', 'series', 'streaming', 0, {
  poster: 'poster-estacao-orbita', provider: 'disney', year: 2026, rating: 8.1, age: '12', seasons: 1, tags: ['Ficção científica', 'Suspense'],
  description: 'A tripulação de uma estação espacial perde contato com a Terra e precisa decidir em quem confiar.',
})
const fronteiraAco = vod('fronteira-aco', 'Fronteira de Aço', 'series', 'streaming', 0, {
  poster: 'poster-fronteira-aco', provider: 'prime', year: 2025, rating: 7.9, age: '16', seasons: 1, tags: ['Ação', 'Ficção científica'],
  description: 'Numa cidade dividida por um muro de sucata, um mecânico vira peça-chave de uma rebelião.',
})
const ultimoEngenheiro = vod('ultimo-engenheiro', 'O Último Engenheiro', 'series', 'streaming', 0, {
  poster: 'poster-ultimo-engenheiro', provider: 'globoplay', year: 2026, rating: 8.3, age: '14', seasons: 1, tags: ['Drama', 'Mistério'],
  description: 'O último engenheiro de uma fábrica desativada guarda o segredo que pode reacender a cidade inteira.',
})

const retornoPoster = sampleContinue[3]

export const movies = [ultimoHorizonte, interestelarLista, duna2, br2049, oppenheimer, retornoPoster]
export const series = [rauls, ruptura, tlou, succession, estacaoOrbita, fronteiraAco, ultimoEngenheiro]

/** Todos os filmes e séries (base do filtro por plataforma e de "Minha Lista"). */
export const claqueteTitles = [...movies, ...series]

/** "Minha Lista": salva no navegador (myListStore); padrão em DEFAULT_MY_LIST. */
export const myList = () => myListStore.ids().map((id) => all.get(id)).filter((v): v is VideoItem => !!v)

export const providerOf = (v: VideoItem) => providers.find((p) => p.id === v.provider)

// ---------- Canais ao vivo
const globo = channel('globo', 'TV Globo HD', 5, program('Jornal Nacional', 'Ao Vivo', 15, 60), {
  free: true, next: 'Novela das Nove', image: media('live-globo'),
})
const multishow = channel('multishow', 'Multishow', 42, program('Prêmio Multishow 2026', 'Multishow • Ao vivo', 40, 180), {
  next: 'Palco Acústico', image: media('live-multishow'),
})
const sportv = channel('sportv', 'SporTV', 39, program('Paulistão Feminino', 'SporTV • Bragantino x Ferroviária • Semifinal', 30, 120), {
  next: 'Resenha Esportiva', image: media('live-sportv'),
})
const sportv2 = channel('sportv2', 'SporTV 2', 40, program('Superliga Feminina', 'SporTV 2 • Osasco x Barueri', 20, 120), {
  next: 'Pós-jogo', image: media('live-sportv2'),
})
const globoNews = channel('globonews', 'GloboNews', 41, program('Jornal das Dez', 'GloboNews', 15, 60), {
  next: 'Edição das Onze', image: media('live-globonews'),
})
const telecinePremium = channel('tc-premium', 'Telecine Premium', 61, program('Duna', 'Telecine Premium • Filme', 50, 166), {
  next: 'Sessão da Madrugada', image: media('live-telecine'),
})

/** Categorias da aba Canais, na ordem das pílulas. */
const baseGroups: ChannelGroup[] = [
  { id: 'favoritos', name: 'Favoritos', icon: 'favorites', channels: [] },
  {
    id: 'abertos', name: 'Canais Abertos', icon: 'openTv',
    channels: [globo, ...fillers('aberto', ['SBT', 'Record', 'Band', 'RedeTV!', 'TV Cultura', 'TV Brasil', 'TV Gazeta', 'Futura', 'Canção Nova'], 6, 'Programação local', media('group-abertos'), true)],
  },
  {
    id: 'esportes', name: 'Esportes', icon: 'sports',
    channels: [sportv, sportv2, ...fillers('esp', ['SporTV 3', 'ESPN', 'ESPN 2', 'ESPN 3', 'ESPN 4', 'Premiere', 'Premiere 2', 'Premiere Clubes', 'Band Sports', 'Combate'], 43, 'Ao vivo: Esportes', media('group-esportes'))],
  },
  {
    id: 'filmes', name: 'Filmes', icon: 'clapper',
    channels: [telecinePremium, ...fillers('tc', ['Telecine Action', 'Telecine Touch', 'Telecine Fun', 'Telecine Pipoca', 'Telecine Cult'], 62, 'Sessão de Cinema', media('group-telecine'))],
  },
  {
    id: 'series', name: 'Séries & Variedades', icon: 'ticket',
    channels: [multishow, ...fillers('hbo', ['HBO', 'HBO 2', 'HBO Family', 'HBO Plus', 'HBO Mundi', 'HBO Pop', 'HBO Xtreme', 'HBO Signature'], 70, 'Série original', media('group-hbo'))],
  },
  {
    id: 'noticias', name: 'Notícias', icon: 'news',
    channels: [globoNews, ...fillers('news', ['CNN Brasil', 'BandNews', 'Record News', 'Jovem Pan News', 'SBT News', 'CNN Internacional', 'BBC News'], 100, 'Jornal ao vivo', media('group-noticias'))],
  },
  {
    id: 'docs', name: 'Documentários', icon: 'documentary',
    channels: fillers('doc', ['Discovery', 'National Geographic', 'History', 'History 2', 'Animal Planet', 'Discovery Science', 'Curta!'], 120, 'Documentário', media('group-docs')),
  },
]

/** "Canais ao vivo • Agora na TV" da Home (TV aberta e fechada). */
export const mostWatched = [globo, multishow, sportv, sportv2, globoNews, telecinePremium]
export const featuredChannel = globo

const all = new Map<string, VideoItem>()
for (const v of [...heroSlides, ...sampleContinue, ...movies, ...series, ...mostWatched, ...baseGroups.flatMap((g) => g.channels)]) {
  if (!all.has(v.id)) all.set(v.id, v)
}

// Episódios também são tocáveis em /assistir/:id (e entram em "Continuar Assistindo").
for (const s of series) {
  for (const season of s.seasons ?? []) {
    for (const e of season.episodes) {
      all.set(e.id, {
        id: e.id,
        title: s.title,
        subtitle: `T${e.season}:E${e.number} • ${e.title}`,
        type: 'episode',
        source: 'streaming',
        streamUrl: SampleStreams.VOD_HLS,
        durationMs: e.durationMs,
        progressMs: 0,
        backdropUrl: e.thumbUrl,
        posterUrl: s.posterUrl,
        description: e.synopsis,
        ageRating: s.ageRating,
        provider: s.provider,
      })
    }
  }
}

export const findById = (id: string) => all.get(id)

/**
 * Inclui/atualiza itens vindos da API (títulos importados por M3U, canais novos, dados atualizados).
 * Itens continuam achados por id no player, na Minha Lista e no "Assistir" das séries.
 */
export function registerItems(items: VideoItem[]) {
  for (const v of items) {
    const prev = all.get(v.id)
    all.set(v.id, prev ? { ...prev, ...v, seasons: v.seasons ?? prev.seasons } : v)
  }
}

/** Grupos de canais; "Favoritos" é montado a partir do armazenamento local. */
export function channelGroups(): ChannelGroup[] {
  const favorites = favoritesStore.ids().map((id) => all.get(id)).filter((v): v is VideoItem => !!v)
  return baseGroups.map((g) => (g.icon === 'favorites' ? { ...g, channels: favorites } : g))
}

/**
 * Itens de exemplo + tudo que o usuário começou a ver (posição salva localmente por cima).
 * O mais recente vem primeiro; assistidos até >= 95% saem da fileira. Sem arte 16:9, usa o pôster.
 */
export function continueWatching(): VideoItem[] {
  const saved = progressStore
    .all()
    .map((p) => {
      const base = all.get(p.itemId)
      return base && { ...base, progressMs: p.positionMs, durationMs: p.durationMs > 0 ? p.durationMs : base.durationMs }
    })
    .filter((v): v is VideoItem => !!v && v.type !== 'live')
  const ids = new Set(saved.map((v) => v.id))
  return [...saved, ...sampleContinue.filter((v) => !ids.has(v.id))].filter(
    (v) => !(v.progressMs > 0 && v.durationMs > 0) || v.progressMs / v.durationMs < 0.95,
  )
}
