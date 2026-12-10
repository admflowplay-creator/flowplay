API = "/api/v1"


def test_login_user(client):
    r = client.post(f"{API}/auth/login", json={"email": "TESTE@flowplay.com.br", "password": "flowplay123"})
    assert r.status_code == 200
    u = r.json()["user"]
    assert u["initial"] == "U" and u["plan_name"] == "Flow Play Premium" and u["plan_status"] == "ativo"
    assert u["reseller_name"] == "Nexus Flow Oficial"
    assert u["plan_label"] == "Flow Play Premium • ativo"


def test_login_wrong_password(client):
    r = client.post(f"{API}/auth/login", json={"email": "teste@flowplay.com.br", "password": "errada"})
    assert r.status_code == 401


def test_login_requires_credentials_or_guest(client):
    assert client.post(f"{API}/auth/login", json={}).status_code == 422


def test_login_guest(client):
    r = client.post(f"{API}/auth/login", json={"guest": True})
    assert r.status_code == 200
    u = r.json()["user"]
    assert u["initial"] == "C" and u["guest"] is True and u["plan_status"] == "convidado"
    me = client.get(f"{API}/auth/me", headers={"Authorization": f"Bearer {r.json()['access_token']}"})
    assert me.status_code == 401  # convidado não tem conta


def test_bad_token(client):
    assert client.get(f"{API}/home", headers={"Authorization": "Bearer lixo"}).status_code == 401


def test_home(client, auth):
    h = client.get(f"{API}/home", headers=auth).json()
    assert [m["title"] for m in h["hero_trending"]] == ["O Último Horizonte", "Rauls", "Duna: Parte Dois", "Ruptura", "The Last of Us"]
    assert [x["id"] for x in h["studio_hubs"]] == ["netflix", "prime", "max", "disney", "appletv", "globoplay"]
    assert h["continue_watching"][0]["id"] == "ruptura"
    assert h["continue_watching"][0]["progress"]["episode"]["id"] == "ruptura-t1e4"
    assert h["live_now"][0]["name"] == "TV Globo HD"
    assert h["live_now"][0]["current_program"]["title"] == "Jornal Nacional"
    assert h["live_now"][0]["next_program"]["title"] == "Novela das Nove"
    years = [m["year"] for m in h["recent_movies"]]
    assert years == sorted(years, reverse=True)
    assert all(m["type"] == "series" for m in h["featured_series"])


def test_home_anonymous_has_no_continue(client):
    assert client.get(f"{API}/home").json()["continue_watching"] == []


def test_catalog_filters(client):
    assert client.get(f"{API}/catalog", params={"type": "series"}).json()["total"] == 7
    assert client.get(f"{API}/catalog", params={"type": "movie"}).json()["total"] == 6
    maxs = client.get(f"{API}/catalog", params={"hub": "max"}).json()
    assert {m["id"] for m in maxs["items"]} == {"duna2", "tlou", "succession"}
    # Sem acentos e por gênero, elenco ou plataforma.
    assert client.get(f"{API}/catalog", params={"q": "ficcao cientifica"}).json()["total"] >= 5
    assert [m["id"] for m in client.get(f"{API}/catalog", params={"q": "PEDRO pascal"}).json()["items"]] == ["tlou"]
    assert client.get(f"{API}/catalog", params={"q": "Estação"}).json()["items"][0]["id"] == "estacao-orbita"
    assert client.get(f"{API}/catalog", params={"hub": "nope"}).status_code == 422
    # Casa pelo início das palavras: "acao" acha Ação, não "Estação".
    acao = {m["id"] for m in client.get(f"{API}/catalog", params={"q": "acao"}).json()["items"]}
    assert acao == {"tlou", "fronteira-aco"}
    assert client.get(f"{API}/catalog", params={"q": "dun"}).json()["items"][0]["id"] == "duna2"


def test_title_detail_with_episodes(client):
    r = client.get(f"{API}/catalog/ruptura").json()
    assert len(r["seasons"]) == 2 and len(r["seasons"][1]["episodes"]) == 6
    assert r["seasons"][1]["episodes"][0]["id"] == "ruptura-t2e1"
    assert client.get(f"{API}/catalog/nao-existe").status_code == 404


def test_channels(client, auth):
    r = client.get(f"{API}/channels").json()
    assert [c["name"] for c in r["categories"]] == [
        "Favoritos", "Canais Abertos", "Esportes", "Filmes", "Séries & Variedades", "Notícias", "Documentários"]
    globo = next(c for c in r["channels"] if c["id"] == "globo")
    assert globo["channel_label"] == "Canal 005"
    p = globo["current_program"]
    assert 0 <= p["progress"] <= 1 and p["start"] < p["end"]
    assert p["end_label"] == globo["next_program"]["start_label"]
    esportes = client.get(f"{API}/channels", params={"category": "Esportes"}).json()["channels"]
    assert esportes and all(c["category"] == "esportes" for c in esportes)
    favs = client.get(f"{API}/channels", params={"category": "favoritos"}, headers=auth).json()["channels"]
    assert {c["id"] for c in favs} == {"globo", "globonews", "sportv", "tc-premium"}
    assert client.get(f"{API}/channels", params={"q": "noticias"}).json()["channels"]
    assert client.get(f"{API}/channels", params={"category": "xyz"}).status_code == 422


def test_favorites_toggle(client, auth):
    assert client.put(f"{API}/channels/multishow/favorite", headers=auth).status_code == 204
    ids = {c["id"] for c in client.get(f"{API}/channels", params={"category": "favoritos"}, headers=auth).json()["channels"]}
    assert "multishow" in ids
    assert client.delete(f"{API}/channels/multishow/favorite", headers=auth).status_code == 204
    assert client.put(f"{API}/channels/multishow/favorite").status_code == 401


def test_pause_ads_rotate_and_events(client):
    first = client.get(f"{API}/ads/pause", params={"platform": "android_tv"}).json()
    assert first["qr_code_url"].startswith("https://api.test/api/v1/ads/r/")
    assert "utm_campaign=" in first["target_url"]
    for _ in range(15):
        nxt = client.get(f"{API}/ads/pause", params={"exclude_id": first["id"]}).json()
        assert nxt["id"] != first["id"]
    ok = client.post(f"{API}/ads/events", json={"ad_id": first["id"], "event_type": "impression", "platform": "web"})
    assert ok.status_code == 201
    assert client.post(f"{API}/ads/events", json={"ad_id": "x", "event_type": "impression", "platform": "web"}).status_code == 404
    assert client.post(f"{API}/ads/events", json={"ad_id": first["id"], "event_type": "nope", "platform": "web"}).status_code == 422
    r = client.get(f"{API}/ads/r/{first['id']}", params={"p": "android_tv"}, follow_redirects=False)
    assert r.status_code == 302 and "utm_content=android_tv" in r.headers["location"]


def test_progress(client, auth):
    assert client.put(f"{API}/progress", json={"media_id": "duna2", "position_s": 600, "duration_s": 9960}, headers=auth).status_code == 204
    cw = client.get(f"{API}/home", headers=auth).json()["continue_watching"]
    assert cw[0]["id"] == "duna2"
    bad = client.put(f"{API}/progress", json={"media_id": "duna2", "episode_id": "ruptura-t1e1", "position_s": 1, "duration_s": 2}, headers=auth)
    assert bad.status_code == 404


M3U = """#EXTM3U
#EXTINF:-1 tvg-id="canal.teste" tvg-chno="500" tvg-logo="https://img.test/logo.png" group-title="Esportes",Canal Teste Esporte
https://stream.test/live/esporte.m3u8
#EXTINF:-1 group-title="Notícias 24h",Canal Notícia Teste
https://stream.test/live/news.m3u8
#EXTINF:-1 group-title="Filmes | Ação",Filme Importado (2021)
https://stream.test/movie/filme.mp4
#EXTINF:-1 group-title="Séries",Série Importada S01E02 O Retorno
https://stream.test/series/s1e2.mp4
#EXTINF:-1 group-title="Séries",Série Importada S02E01
https://stream.test/series/s2e1.mp4
#EXTINF:-1,Sem URL valida
nao-e-url
"""


def test_import_m3u_requires_admin(client):
    files = {"file": ("lista.m3u", M3U, "audio/x-mpegurl")}
    assert client.post(f"{API}/admin/import-m3u", files=files).status_code == 401


def test_import_m3u_file(client):
    files = {"file": ("lista.m3u", M3U, "audio/x-mpegurl")}
    r = client.post(f"{API}/admin/import-m3u", files=files, headers={"X-Admin-Token": "test-admin"})
    assert r.status_code == 200, r.text
    rep = r.json()
    assert (rep["channels_created"], rep["movies_created"], rep["series_created"], rep["episodes_created"]) == (2, 1, 1, 2)
    assert any("inválida" in w for w in rep["warnings"])
    ch = client.get(f"{API}/channels", params={"q": "canal teste esporte"}).json()["channels"][0]
    assert ch["channel_number"] == 500 and ch["category"] == "esportes"
    news = client.get(f"{API}/channels", params={"q": "canal noticia teste"}).json()["channels"][0]
    assert news["category"] == "noticias"
    movie = client.get(f"{API}/catalog", params={"q": "filme importado"}).json()["items"][0]
    assert movie["year"] == 2021
    serie = client.get(f"{API}/catalog/m3u-serie-importada").json()
    assert [s["number"] for s in serie["seasons"]] == [1, 2] and serie["duration_or_seasons"] == "2 temporadas"
    assert serie["seasons"][0]["episodes"][0]["title"] == "O Retorno"
    # Reimportar atualiza em vez de duplicar.
    again = client.post(f"{API}/admin/import-m3u", files=files, headers={"X-Admin-Token": "test-admin"}).json()
    assert again["channels_created"] == 0 and again["channels_updated"] == 2 and again["episodes_updated"] == 2


def test_import_m3u_needs_one_source(client):
    r = client.post(f"{API}/admin/import-m3u", headers={"X-Admin-Token": "test-admin"})
    assert r.status_code == 422


def test_cors_preflight(client):
    r = client.options(f"{API}/home", headers={"Origin": "http://localhost:5173", "Access-Control-Request-Method": "GET"})
    assert r.headers.get("access-control-allow-origin") == "http://localhost:5173"
