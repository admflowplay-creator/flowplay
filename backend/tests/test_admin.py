from datetime import datetime, timezone

API = "/api/v1"
ADMIN = {"X-Admin-Token": "test-admin"}


def test_admin_requires_token(client):
    for method, path in [("get", "/admin/stats"), ("get", "/admin/users"), ("get", "/admin/ads"),
                         ("get", "/admin/catalog"), ("get", "/admin/channels"), ("get", "/admin/resellers")]:
        assert getattr(client, method)(f"{API}{path}").status_code == 401
    assert client.get(f"{API}/admin/stats", headers={"X-Admin-Token": "errado"}).status_code == 401


def test_stats(client):
    client.post(f"{API}/ads/events", json={"ad_id": "flow-parceiros", "event_type": "impression", "platform": "android_tv"})
    client.get(f"{API}/ads/r/flow-parceiros?p=android_tv", follow_redirects=False)
    s = client.get(f"{API}/admin/stats", headers=ADMIN).json()
    assert s["users"]["total"] >= 1 and s["users"]["active"] >= 1
    assert s["resellers"]["active"] >= 1
    assert s["catalog"]["movies"] > 0 and s["catalog"]["series"] > 0 and s["catalog"]["channels"] > 0
    assert s["ads"]["scans"] >= 1 and s["ads"]["impressions"] >= 1
    assert len(s["ads"]["top_campaigns"]) <= 5
    assert s["ads"]["top_campaigns"][0]["scans"] >= 1
    tv = next(p for p in s["ads"]["by_platform"] if p["platform"] == "android_tv")
    assert tv["scans"] >= 1


def test_users_crud(client):
    resellers = client.get(f"{API}/admin/resellers", headers=ADMIN).json()["items"]
    rid = resellers[0]["id"]
    body = {"name": "Maria Cliente", "email": "Maria@Exemplo.com", "password": "segredo1", "reseller_id": rid,
            "plan_name": "Flow Play Básico", "plan_status": "ativo"}
    r = client.post(f"{API}/admin/users", json=body, headers=ADMIN)
    assert r.status_code == 201, r.text
    user = r.json()
    assert user["email"] == "maria@exemplo.com" and user["reseller_name"]
    assert client.post(f"{API}/admin/users", json=body, headers=ADMIN).status_code == 409
    assert client.post(f"{API}/admin/users", json={**body, "email": "x"}, headers=ADMIN).status_code == 422

    # Pode entrar com a senha criada.
    assert client.post(f"{API}/auth/login", json={"email": "maria@exemplo.com", "password": "segredo1"}).status_code == 200

    found = client.get(f"{API}/admin/users", params={"q": "maria"}, headers=ADMIN).json()
    assert [u["id"] for u in found["items"]] == [user["id"]]

    uid = user["id"]
    old = datetime.fromisoformat(user["expires_at"])
    renewed = client.patch(f"{API}/admin/users/{uid}", json={"renew_days": 30}, headers=ADMIN).json()
    assert (datetime.fromisoformat(renewed["expires_at"]) - old).days == 30

    suspended = client.patch(f"{API}/admin/users/{uid}", json={"plan_status": "suspenso"}, headers=ADMIN).json()
    assert suspended["plan_status"] == "suspenso"
    only = client.get(f"{API}/admin/users", params={"plan_status": "suspenso"}, headers=ADMIN).json()["items"]
    assert all(u["plan_status"] == "suspenso" for u in only) and uid in [u["id"] for u in only]

    client.patch(f"{API}/admin/users/{uid}", json={"password": "novasenha"}, headers=ADMIN)
    assert client.post(f"{API}/auth/login", json={"email": "maria@exemplo.com", "password": "novasenha"}).status_code == 200
    assert client.patch(f"{API}/admin/users/{uid}", json={"renew_days": 7}, headers=ADMIN).status_code == 422

    assert client.delete(f"{API}/admin/users/{uid}", headers=ADMIN).status_code == 204
    assert client.delete(f"{API}/admin/users/{uid}", headers=ADMIN).status_code == 404


def test_resellers(client):
    r = client.post(f"{API}/admin/resellers", json={"name": "Parceiro Sul Fibra"}, headers=ADMIN)
    assert r.status_code == 201, r.text
    rs = r.json()
    assert rs["slug"] == "parceiro-sul-fibra" and rs["users"] == 0
    assert client.post(f"{API}/admin/resellers", json={"name": "Outro", "slug": "parceiro-sul-fibra"}, headers=ADMIN).status_code == 409
    assert client.post(f"{API}/admin/resellers", json={"name": "Outro", "slug": "Com Espaço"}, headers=ADMIN).status_code == 422
    off = client.patch(f"{API}/admin/resellers/{rs['id']}", json={"active": False, "name": "Sul Fibra"}, headers=ADMIN).json()
    assert off["active"] is False and off["name"] == "Sul Fibra"
    listed = client.get(f"{API}/admin/resellers", headers=ADMIN).json()["items"]
    assert any(x["users"] >= 1 for x in listed)


def test_ads_crud(client):
    body = {"brand": "Pizzaria Forno Vivo", "headline": "2 pizzas por R$ 59", "subhead": "Só hoje",
            "cta_text": "Peça agora", "target_url": "https://exemplo.com/pizza"}
    r = client.post(f"{API}/admin/ads", json=body, headers=ADMIN)
    assert r.status_code == 201, r.text
    ad = r.json()
    assert ad["id"] == "pizzaria-forno-vivo" and ad["metrics"]["impressions"] == 0
    assert ad["qr_code_url"].endswith(f"/ads/r/{ad['id']}?p=web") or "/ads/r/" in ad["qr_code_url"]
    second = client.post(f"{API}/admin/ads", json=body, headers=ADMIN).json()
    assert second["id"] == "pizzaria-forno-vivo-2"
    assert client.post(f"{API}/admin/ads", json={**body, "target_url": "javascript:alert(1)"}, headers=ADMIN).status_code == 422

    client.post(f"{API}/ads/events", json={"ad_id": ad["id"], "event_type": "impression", "platform": "web"})
    items = client.get(f"{API}/admin/ads", headers=ADMIN).json()["items"]
    assert next(a for a in items if a["id"] == ad["id"])["metrics"]["impressions"] == 1

    off = client.patch(f"{API}/admin/ads/{ad['id']}", json={"active": False}, headers=ADMIN).json()
    assert off["active"] is False
    assert client.delete(f"{API}/admin/ads/{ad['id']}", headers=ADMIN).status_code == 204
    assert client.delete(f"{API}/admin/ads/{second['id']}", headers=ADMIN).status_code == 204
    assert client.patch(f"{API}/admin/ads/{ad['id']}", json={"active": True}, headers=ADMIN).status_code == 404


ADMIN_M3U = """#EXTM3U
#EXTINF:-1 tvg-id="adm1" tvg-chno="901" group-title="Esportes",Canal Admin Um
http://exemplo.test/adm1.m3u8
#EXTINF:-1 tvg-id="adm2" tvg-chno="902" group-title="Esportes",Canal Admin Dois
http://exemplo.test/adm2.m3u8
"""
SERIE_M3U = """#EXTM3U
#EXTINF:-1 group-title="Séries",Serie Admin Apagar S01E01 Piloto
http://exemplo.test/serie/adm-s1e1.mp4
"""


def _import(client, text=ADMIN_M3U):
    files = {"file": ("adm.m3u", text, "audio/x-mpegurl")}
    r = client.post(f"{API}/admin/import-m3u", files=files, headers=ADMIN)
    assert r.status_code == 200, r.text


def test_catalog_admin(client):
    movies = client.get(f"{API}/admin/catalog", params={"type": "movie"}, headers=ADMIN).json()["items"]
    target = next(m for m in movies if not m["is_trending"])
    try:
        on = client.patch(f"{API}/admin/catalog/{target['id']}", json={"is_trending": True}, headers=ADMIN).json()
        assert on["is_trending"] and on["trending_rank"]
        hero = client.get(f"{API}/home").json()["hero_trending"]
        assert hero[-1]["id"] == target["id"]
        renamed = client.patch(f"{API}/admin/catalog/{target['id']}", json={"title": "Título Renomeado XYZ", "is_trending": False},
                               headers=ADMIN).json()
        assert renamed["title"] == "Título Renomeado XYZ" and renamed["trending_rank"] is None
        assert client.get(f"{API}/admin/catalog", params={"q": "renomeado"}, headers=ADMIN).json()["total"] == 1
        assert client.patch(f"{API}/admin/catalog/{target['id']}", json={"studio_hub": "nao-existe"}, headers=ADMIN).status_code == 422
    finally:
        client.patch(f"{API}/admin/catalog/{target['id']}", json={"title": target["title"], "is_trending": False}, headers=ADMIN)

    _import(client, SERIE_M3U)
    serie = client.get(f"{API}/admin/catalog", params={"q": "serie admin apagar"}, headers=ADMIN).json()["items"]
    assert len(serie) == 1 and serie[0]["episodes"] == 1
    sid = serie[0]["id"]
    assert client.delete(f"{API}/admin/catalog/{sid}", headers=ADMIN).status_code == 204
    assert client.get(f"{API}/catalog/{sid}").status_code == 404


def test_channels_admin(client, auth):
    _import(client)
    chans = client.get(f"{API}/admin/channels", params={"q": "canal admin"}, headers=ADMIN).json()["items"]
    assert len(chans) == 2 and all(c["category"] == "esportes" for c in chans)
    cid = chans[0]["id"]
    upd = client.patch(f"{API}/admin/channels/{cid}", json={"name": "Canal Editado", "category": "noticias",
                                                              "program_start": "10:00", "program_end": "11:30"}, headers=ADMIN)
    assert upd.status_code == 200, upd.text
    assert upd.json()["name"] == "Canal Editado" and upd.json()["program_start"] == "10:00"
    assert client.get(f"{API}/admin/channels", params={"category": "noticias", "q": "editado"}, headers=ADMIN).json()["total"] == 1
    assert client.patch(f"{API}/admin/channels/{cid}", json={"category": "inventada"}, headers=ADMIN).status_code == 422
    assert client.patch(f"{API}/admin/channels/{cid}", json={"program_end": "25:00"}, headers=ADMIN).status_code == 422

    assert client.put(f"{API}/channels/{cid}/favorite", headers=auth).status_code == 204
    for c in chans:
        assert client.delete(f"{API}/admin/channels/{c['id']}", headers=ADMIN).status_code == 204
    assert cid not in [c["id"] for c in client.get(f"{API}/channels").json()["channels"]]
