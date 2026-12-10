"""Seed da primeira inicialização: o mesmo catálogo de demonstração dos apps Web/Android."""
from __future__ import annotations

from datetime import datetime, time, timedelta, timezone

from sqlmodel import Session, select

from .catalog import channel_search_text, media_search_text
from .config import settings
from .models import Episode, FavoriteChannel, LiveChannel, MediaItem, PauseAd, Reseller, User, WatchProgress
from .security import hash_password

# Streams públicos de teste (troque pelas URLs reais dos títulos e canais).
VOD_HLS = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
LIVE_HLS = "https://test-streams.mux.dev/tos_ismc/main.m3u8"
PREVIEWS = [LIVE_HLS, VOD_HLS]

Q = "4K HDR"


def media(key: str) -> str:
    return f"/media/{key}.jpg"


def runtime(minutes: int) -> str:
    h, m = divmod(minutes, 60)
    return f"{h}h {m:02d}m" if h else f"{m} min"


# (id, título, tipo, minutos | temporadas, opções)
TITLES: list[dict] = [
    dict(id="ultimo-horizonte", title="O Último Horizonte", type="movie", minutes=134, backdrop="hero-horizonte",
         poster="poster-horizonte", year=2026, rating=9.1, age="14", quality=Q, hub="netflix", badge="🔥 EM ALTA #1",
         preview=PREVIEWS[0], trending=1, genres=["Ficção científica", "Aventura", "Drama"],
         synopsis="Uma missão solitária atravessa os limites do espaço conhecido em busca de respostas sobre o futuro da humanidade."),
    dict(id="rauls", title="Rauls", type="series", seasons=1, backdrop="hero-rauls", poster="poster-rauls", year=2026,
         rating=8.6, age="16", quality=Q, hub="globoplay", badge="RECÉM-ADICIONADO", preview=PREVIEWS[1], trending=2,
         genres=["Drama", "Comédia", "Música"],
         synopsis="Entre o trânsito de São Paulo e as noites de estúdio, Raul tenta transformar uma última chance em uma carreira inteira."),
    dict(id="duna2", title="Duna: Parte Dois", type="movie", minutes=166, backdrop="hero-duna2", poster="poster-duna2",
         year=2024, rating=9.4, age="14", quality=Q, hub="max", badge="★ 9.4 • MAIS BEM AVALIADO", preview=PREVIEWS[0],
         trending=3, genres=["Ficção científica", "Aventura", "Épico"],
         cast=["Timothée Chalamet", "Zendaya", "Rebecca Ferguson", "Austin Butler"],
         synopsis="Paul Atreides se une aos Fremen em uma jornada de vingança enquanto tenta evitar um futuro terrível que só ele pode prever."),
    dict(id="ruptura", title="Ruptura", type="series", seasons=2, backdrop="hero-ruptura", poster="poster-ruptura",
         year=2025, rating=8.9, age="16", quality=Q, hub="appletv", badge="🔥 EM ALTA #2", preview=PREVIEWS[1], trending=4,
         genres=["Suspense", "Drama", "Mistério"], cast=["Adam Scott", "Britt Lower", "Patricia Arquette", "John Turturro"],
         synopsis="Funcionários de uma empresa misteriosa passam por um procedimento que separa as memórias do trabalho das da vida pessoal."),
    dict(id="tlou", title="The Last of Us", type="series", seasons=2, backdrop="hero-tlou", poster="poster-tlou", year=2025,
         rating=8.8, age="18", quality=Q, hub="max", badge="RECÉM-ADICIONADO", preview=PREVIEWS[0], trending=5,
         genres=["Drama", "Ação", "Pós-apocalíptico"], cast=["Pedro Pascal", "Bella Ramsey"],
         synopsis="Vinte anos após o colapso da civilização, Joel precisa atravessar um país devastado com Ellie, uma adolescente que pode ser a chave para a sobrevivência."),
    dict(id="interestelar-lista", title="Interestelar", type="movie", minutes=169, backdrop="cw-interestelar",
         poster="poster-interestelar", year=2014, rating=9.2, age="10", quality=Q, hub="prime",
         genres=["Ficção científica", "Drama", "Aventura"], cast=["Matthew McConaughey", "Anne Hathaway", "Jessica Chastain"],
         synopsis="Com a Terra à beira do colapso, um grupo de exploradores atravessa um buraco de minhoca em busca de um novo lar."),
    dict(id="br2049", title="Blade Runner 2049", type="movie", minutes=164, poster="poster-br2049", year=2017, rating=8.7,
         age="14", quality=Q, hub="netflix", genres=["Ficção científica", "Neo-noir"],
         cast=["Ryan Gosling", "Harrison Ford", "Ana de Armas"],
         synopsis="Um novo blade runner descobre um segredo enterrado há décadas que pode mergulhar o que resta da sociedade no caos."),
    dict(id="oppenheimer", title="Oppenheimer", type="movie", minutes=180, poster="poster-oppenheimer", year=2023, rating=9.0,
         age="16", quality=Q, hub="prime", genres=["Drama", "Histórico", "Biografia"],
         cast=["Cillian Murphy", "Emily Blunt", "Robert Downey Jr."],
         synopsis="A história do físico que liderou o projeto que mudou o século XX e do peso que carregou depois."),
    dict(id="retorno", title="Retorno a Marte", type="movie", minutes=118, backdrop="cw-retorno", poster="poster-retorno",
         year=2025, rating=7.8, age="12", hub="disney", genres=["Ficção científica", "Drama"],
         synopsis="Uma tripulação volta ao planeta vermelho para entender por que a primeira base foi abandonada."),
    dict(id="succession", title="Succession", type="series", seasons=2, poster="poster-succession", year=2023, rating=8.9,
         age="16", hub="max", genres=["Drama", "Sátira"], cast=["Brian Cox", "Jeremy Strong", "Sarah Snook", "Kieran Culkin"],
         synopsis="Os herdeiros de um conglomerado de mídia disputam o controle da empresa enquanto o patriarca se recusa a sair de cena."),
    dict(id="estacao-orbita", title="Estação Órbita", type="series", seasons=1, poster="poster-estacao-orbita", year=2026,
         rating=8.1, age="12", hub="disney", genres=["Ficção científica", "Suspense"],
         synopsis="A tripulação de uma estação espacial perde contato com a Terra e precisa decidir em quem confiar."),
    dict(id="fronteira-aco", title="Fronteira de Aço", type="series", seasons=1, poster="poster-fronteira-aco", year=2025,
         rating=7.9, age="16", hub="prime", genres=["Ação", "Ficção científica"],
         synopsis="Numa cidade dividida por um muro de sucata, um mecânico vira peça-chave de uma rebelião."),
    dict(id="ultimo-engenheiro", title="O Último Engenheiro", type="series", seasons=1, poster="poster-ultimo-engenheiro",
         year=2026, rating=8.3, age="14", hub="globoplay", genres=["Drama", "Mistério"],
         synopsis="O último engenheiro de uma fábrica desativada guarda o segredo que pode reacender a cidade inteira."),
]

# ---------- Episódios: mesmo gerador determinístico do web (ids "<série>-t1e3").
EP_TITLES = [
    "O Começo", "Linha de Frente", "Sinais", "Ponto Cego", "A Travessia", "Contagem Regressiva",
    "Ecos", "Sob Pressão", "Fora do Mapa", "O Outro Lado", "Ponto de Ruptura", "Última Chamada",
]
EP_SYNOPSES = [
    "Uma decisão tomada às pressas muda o rumo de todos.",
    "Velhas alianças são postas à prova quando um segredo vem à tona.",
    "Uma pista inesperada leva o grupo a um lugar que ninguém queria revisitar.",
    "O preço de seguir em frente fica mais alto do que o previsto.",
    "Entre a dúvida e o dever, alguém precisa escolher um lado.",
    "Uma noite longa termina com uma revelação que ninguém esperava.",
]
EP_THUMBS = [
    "cw-ep4", "cw-interestelar", "cw-cosmos", "cw-retorno", "live-multishow", "live-telecine",
    "group-docs", "group-noticias", "hero-rauls", "hero-tlou", "hero-duna2", "live-globo",
]


def js_hash(s: str) -> int:
    """Equivalente ao hash do catálogo web (Math.imul(31, h) + charCode, 32 bits)."""
    h = 0
    for ch in s:
        h = (31 * h + ord(ch)) & 0xFFFFFFFF
    return h & 0x7FFFFFFF


def make_episodes(series_id: str, seasons: int) -> list[Episode]:
    h = js_hash(series_id)
    out = []
    for si in range(seasons):
        for ei in range(6):
            k = h + si * 6 + ei
            out.append(Episode(
                id=f"{series_id}-t{si + 1}e{ei + 1}", media_id=series_id, season_number=si + 1, episode_number=ei + 1,
                title=EP_TITLES[k % len(EP_TITLES)], synopsis=EP_SYNOPSES[(k * 7) % len(EP_SYNOPSES)],
                duration_min=42 + ((k * 13) % 17), thumbnail_url=media(EP_THUMBS[k % len(EP_THUMBS)]), stream_url=VOD_HLS,
            ))
    return out


# ---------- Canais ao vivo (7 categorias; "favoritos" é por usuário)
def t(hhmm: str) -> time:
    h, m = hhmm.split(":")
    return time(int(h), int(m))


# id, número, nome, categoria, programa, início, fim, a seguir, imagem, sinal aberto, posição na Home
MAIN_CHANNELS = [
    ("globo", 5, "TV Globo HD", "abertos", "Jornal Nacional", "20:30", "21:30", "Novela das Nove", "live-globo", True, 1),
    ("multishow", 42, "Multishow", "series", "Prêmio Multishow 2026", "19:00", "22:00", "Palco Acústico", "live-multishow", False, 2),
    ("sportv", 39, "SporTV", "esportes", "Paulistão Feminino • Bragantino x Ferroviária", "19:30", "21:30", "Resenha Esportiva", "live-sportv", False, 3),
    ("sportv2", 40, "SporTV 2", "esportes", "Superliga Feminina • Osasco x Barueri", "20:00", "22:00", "Pós-jogo", "live-sportv2", False, 4),
    ("globonews", 41, "GloboNews", "noticias", "Jornal das Dez", "22:00", "23:00", "Edição das Onze", "live-globonews", False, 5),
    ("tc-premium", 61, "Telecine Premium", "filmes", "Duna", "19:10", "21:56", "Sessão da Madrugada", "live-telecine", False, 6),
]

FILLERS = [
    ("aberto", "abertos", ["SBT", "Record", "Band", "RedeTV!", "TV Cultura", "TV Brasil", "TV Gazeta", "Futura", "Canção Nova"], 6, "Programação local", "group-abertos", True),
    ("esp", "esportes", ["SporTV 3", "ESPN", "ESPN 2", "ESPN 3", "ESPN 4", "Premiere", "Premiere 2", "Premiere Clubes", "Band Sports", "Combate"], 43, "Ao vivo: Esportes", "group-esportes", False),
    ("tc", "filmes", ["Telecine Action", "Telecine Touch", "Telecine Fun", "Telecine Pipoca", "Telecine Cult"], 62, "Sessão de Cinema", "group-telecine", False),
    ("hbo", "series", ["HBO", "HBO 2", "HBO Family", "HBO Plus", "HBO Mundi", "HBO Pop", "HBO Xtreme", "HBO Signature"], 70, "Série original", "group-hbo", False),
    ("news", "noticias", ["CNN Brasil", "BandNews", "Record News", "Jovem Pan News", "SBT News", "CNN Internacional", "BBC News"], 100, "Jornal ao vivo", "group-noticias", False),
    ("doc", "docs", ["Discovery", "National Geographic", "History", "History 2", "Animal Planet", "Discovery Science", "Curta!"], 120, "Documentário", "group-docs", False),
]

DEFAULT_FAVORITES = ["globo", "globonews", "sportv", "tc-premium"]


def build_channels() -> list[LiveChannel]:
    out = [
        LiveChannel(id=cid, channel_number=num, name=name, category=cat, current_program=prog,
                    program_start=t(start), program_end=t(end), next_program=nxt, thumbnail_url=media(img),
                    stream_url=LIVE_HLS, is_free_signal=free, popularity_rank=rank)
        for cid, num, name, cat, prog, start, end, nxt, img, free, rank in MAIN_CHANNELS
    ]
    for prefix, cat, names, first, prog, img, free in FILLERS:
        for i, name in enumerate(names):
            # Blocos de 60, 90 ou 120 min começando em horários escalonados.
            length = (60, 90, 120)[i % 3]
            start_min = (18 * 60 + i * 25) % (24 * 60)
            end_min = (start_min + length) % (24 * 60)
            out.append(LiveChannel(
                id=f"{prefix}-{i}", channel_number=first + i, name=name, category=cat, current_program=prog,
                program_start=time(start_min // 60, start_min % 60), program_end=time(end_min // 60, end_min % 60),
                next_program="A seguir na programação", thumbnail_url=media(img), stream_url=LIVE_HLS, is_free_signal=free,
            ))
    return out


# ---------- Pause Ads (marcas próprias; campanhas de terceiros entram pelo admin, com autorização do anunciante)
def build_ads() -> list[PauseAd]:
    p = settings.partners_url
    return [
        PauseAd(id="flow-parceiros", brand="Flow Play Parceiros", headline="SUA MARCA NA PAUSA\nMAIS VISTA DA CASA.",
                subhead="Anúncios imersivos em tela cheia, só quando o espectador decide pausar.",
                cta_text="Seja um Revendedor ou Anuncie", target_url=p, background="#FF5500,#FF007A,#6800FF,#09090F", accent="#FF007A"),
        PauseAd(id="nexus-fibra", brand="Nexus Fibra", headline="1 GIGA DE FIBRA.\nZERO TRAVAMENTO.",
                subhead="Internet para maratonar em 4K HDR em todas as telas da casa.",
                cta_text="Assine com desconto de afiliado", target_url=f"{p}?oferta=nexus-fibra",
                background="#6800FF,#2A0A6B,#09090F", accent="#FF5500"),
        PauseAd(id="flow-premium-4k", brand="Flow Play Premium", headline="CINEMA EM 4K HDR.\nNA SUA SALA.",
                subhead="Assine o Premium e assista em até 4 telas ao mesmo tempo, sem intervalos.",
                cta_text="Conheça o Premium", target_url=f"{p}?oferta=premium-4k",
                background="#FF007A,#6800FF,#09090F", accent="#FF5500"),
        PauseAd(id="nexus-revenda", brand="Nexus Flow Revenda", headline="REVENDA FLOW PLAY.\nRENDA RECORRENTE.",
                subhead="Leve filmes, séries e TV ao vivo para os seus clientes com a sua marca.",
                cta_text="Seja um Revendedor", target_url=f"{p}?programa=revenda",
                background="#FF5500,#B8003F,#09090F", accent="#6800FF"),
    ]


def seed_if_empty(session: Session) -> bool:
    """Popula o banco só na primeira inicialização (sem nenhum revendedor). Devolve True se semeou."""
    if session.exec(select(Reseller)).first():
        return False

    reseller = Reseller(name="Nexus Flow Oficial", slug="nexus-flow-oficial", active=True)
    session.add(reseller)
    session.flush()

    user = User(
        reseller_id=reseller.id, name="Usuário Teste", email=settings.seed_user_email.lower(),
        password_hash=hash_password(settings.seed_user_password), plan_name="Flow Play Premium", plan_status="ativo",
        expires_at=datetime.now(timezone.utc) + timedelta(days=365),
    )
    session.add(user)

    now = datetime.now(timezone.utc)
    for i, d in enumerate(TITLES):
        seasons = d.get("seasons")
        m = MediaItem(
            id=d["id"], type=d["type"], title=d["title"], synopsis=d.get("synopsis"), year=d.get("year"),
            rating=d.get("rating"), quality=d.get("quality"), studio_hub=d.get("hub"), genres=d.get("genres", []),
            cast=d.get("cast", []), age_rating=d.get("age"), badge=d.get("badge"),
            duration_min=d.get("minutes"),
            duration_or_seasons=runtime(d["minutes"]) if d["type"] == "movie" else f"{seasons} temporada{'s' if seasons > 1 else ''}",
            backdrop_url=media(d["backdrop"]) if d.get("backdrop") else None,
            poster_url=media(d["poster"]) if d.get("poster") else None,
            preview_url=d.get("preview") or PREVIEWS[i % 2], stream_url=VOD_HLS,
            is_trending=bool(d.get("trending")), trending_rank=d.get("trending"),
            created_at=now - timedelta(days=i),
        )
        m.search_text = media_search_text(m)
        session.add(m)
        if seasons:
            session.add_all(make_episodes(m.id, seasons))

    channels = build_channels()
    for c in channels:
        c.search_text = channel_search_text(c)
    session.add_all(channels)
    session.add_all(build_ads())
    session.flush()

    session.add_all(FavoriteChannel(user_id=user.id, channel_id=cid) for cid in DEFAULT_FAVORITES)
    # "Continuar assistindo" do usuário de teste.
    session.add_all([
        WatchProgress(user_id=user.id, media_id="ruptura", episode_id="ruptura-t1e4", position_s=18 * 60, duration_s=50 * 60,
                      updated_at=now - timedelta(hours=1)),
        WatchProgress(user_id=user.id, media_id="interestelar-lista", position_s=72 * 60, duration_s=169 * 60,
                      updated_at=now - timedelta(hours=5)),
        WatchProgress(user_id=user.id, media_id="retorno", position_s=20 * 60, duration_s=118 * 60,
                      updated_at=now - timedelta(days=1)),
    ])
    session.commit()
    return True
