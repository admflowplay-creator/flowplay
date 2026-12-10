"""Modo Firestore (contra o Firestore falso em memória de fake_firestore.py).

Num `pytest` normal (modo SQLite), test_suite_in_firestore_mode roda a suíte inteira de novo num subprocesso
com FLOWPLAY_TEST_FIRESTORE=1; lá, os testes específicos abaixo também rodam.
"""
import os
import subprocess
import sys
from pathlib import Path

import pytest

from app import store
from app.db import engine
from app.seed import seed_if_empty

from .conftest import FIRESTORE_MODE

API = "/api/v1"
ADMIN = {"X-Admin-Token": "test-admin"}
firestore_only = pytest.mark.skipif(not FIRESTORE_MODE, reason="só no modo Firestore")

M3U = """#EXTM3U
#EXTINF:-1 group-title="Notícias",Canal Fire Um
https://exemplo.com/fire1.m3u8
#EXTINF:-1 group-title="Filmes",Filme Fire (2024)
https://exemplo.com/movie/fire.mp4
#EXTINF:-1 group-title="Séries",Serie Fire S01E01 Piloto
https://exemplo.com/serie-fire/1.mp4
#EXTINF:-1 group-title="Séries",Serie Fire S01E02
https://exemplo.com/serie-fire/2.mp4
"""


@pytest.mark.skipif(FIRESTORE_MODE, reason="já estamos no modo Firestore")
def test_suite_in_firestore_mode():
    env = {**os.environ, "FLOWPLAY_TEST_FIRESTORE": "1"}
    proc = subprocess.run([sys.executable, "-m", "pytest", "-q", "-p", "no:cacheprovider"],
                          cwd=Path(__file__).resolve().parents[1], env=env, capture_output=True, text=True, timeout=600)
    assert proc.returncode == 0, proc.stdout[-4000:] + proc.stderr[-2000:]


@firestore_only
def test_health_reports_firestore(client):
    assert client.get("/health").json() == {"status": "ok", "db": "firestore"}


@firestore_only
def test_seed_written_to_firestore(client, fake_db):
    stats = client.get(f"{API}/admin/stats", headers=ADMIN).json()
    assert len(fake_db.docs("resellers")) == stats["resellers"]["total"]
    assert len(fake_db.docs("live_channels")) == stats["catalog"]["channels"]
    assert len(fake_db.docs("episodes")) == stats["catalog"]["episodes"]
    ch = next(iter(fake_db.docs("live_channels").values()))
    assert isinstance(ch["program_start"], str)  # time -> "HH:MM:SS"


@firestore_only
def test_writes_restart_and_metrics(client, fake_db):
    rid = client.get(f"{API}/admin/resellers", headers=ADMIN).json()["items"][0]["id"]
    body = {"name": "Cliente Fire", "email": "fire@exemplo.com", "password": "segredo1", "reseller_id": rid}
    user = client.post(f"{API}/admin/users", json=body, headers=ADMIN).json()
    assert fake_db.docs("users")[str(user["id"])]["email"] == "fire@exemplo.com"
    client.patch(f"{API}/admin/users/{user['id']}", json={"plan_status": "suspenso"}, headers=ADMIN)
    assert fake_db.docs("users")[str(user["id"])]["plan_status"] == "suspenso"

    for _ in range(3):
        client.post(f"{API}/ads/events", json={"ad_id": "flow-parceiros", "event_type": "impression", "platform": "web"})
    before = client.get(f"{API}/admin/stats", headers=ADMIN).json()

    # "Reinício" da API: o cache local é recriado só com o que está no Firestore.
    reads = fake_db.reads
    store.bootstrap(engine, seed_if_empty)
    after = client.get(f"{API}/admin/stats", headers=ADMIN).json()
    assert after["users"] == before["users"]
    assert after["catalog"] == before["catalog"]
    assert after["ads"]["impressions"] == before["ads"]["impressions"]
    assert after["ads"]["by_platform"] == before["ads"]["by_platform"]
    assert fake_db.reads > reads

    # Eventos novos não reaproveitam ids de eventos antigos (que não estão no cache).
    n_events = len(fake_db.docs("ad_events"))
    client.post(f"{API}/ads/events", json={"ad_id": "flow-parceiros", "event_type": "impression", "platform": "web"})
    assert len(fake_db.docs("ad_events")) == n_events + 1
    assert client.get(f"{API}/admin/stats", headers=ADMIN).json()["ads"]["impressions"] == after["ads"]["impressions"] + 1

    # Depois do boot, navegar no catálogo não lê o Firestore.
    reads = fake_db.reads
    token = client.post(f"{API}/auth/login", json={"email": "teste@flowplay.com.br", "password": "flowplay123"}).json()["access_token"]
    auth = {"Authorization": f"Bearer {token}"}
    for path in ("/home", "/catalog?type=movie", "/catalog?q=duna", "/channels", "/catalog/duna2"):
        assert client.get(f"{API}{path}", headers=auth).status_code == 200
    assert fake_db.reads == reads

    client.delete(f"{API}/admin/users/{user['id']}", headers=ADMIN)
    assert str(user["id"]) not in fake_db.docs("users")


@firestore_only
def test_m3u_import_in_batches(client, fake_db):
    old = store.BATCH_LIMIT
    files = {"file": ("fire.m3u", M3U, "audio/x-mpegurl")}
    r = client.post(f"{API}/admin/import-m3u", files=files, headers=ADMIN)
    assert r.status_code == 200, r.text
    assert store.BATCH_LIMIT == old
    assert "m3u-serie-fire" in fake_db.docs("media_items")
    assert {"m3u-serie-fire-t1e1", "m3u-serie-fire-t1e2"} <= set(fake_db.docs("episodes"))
    assert fake_db.docs("media_items")["m3u-serie-fire"]["duration_or_seasons"] == "1 temporada"
    cid = next(k for k, v in fake_db.docs("live_channels").items() if v["name"] == "Canal Fire Um")
    client.delete(f"{API}/admin/channels/{cid}", headers=ADMIN)
    assert cid not in fake_db.docs("live_channels")
    for mid in ("m3u-serie-fire", next(k for k, v in fake_db.docs("media_items").items() if v["title"] == "Filme Fire")):
        client.delete(f"{API}/admin/catalog/{mid}", headers=ADMIN)
    assert "m3u-serie-fire-t1e1" not in fake_db.docs("episodes")


@firestore_only
def test_firestore_failure_rolls_back_cache(client, fake_db):
    item = client.get(f"{API}/admin/catalog?q=duna", headers=ADMIN).json()["items"][0]
    fake_db.fail_next_commit = True
    with pytest.raises(RuntimeError):
        client.patch(f"{API}/admin/catalog/{item['id']}", json={"title": "Não Gravou"}, headers=ADMIN)
    again = client.get(f"{API}/admin/catalog?q=duna", headers=ADMIN).json()["items"][0]
    assert again["title"] == item["title"]
    assert fake_db.docs("media_items")[item["id"]]["title"] == item["title"]
