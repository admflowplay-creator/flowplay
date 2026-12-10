import os
import tempfile

import pytest

_tmp = tempfile.mkdtemp()
os.environ["DATABASE_URL"] = f"sqlite:///{_tmp}/test.db"
os.environ["JWT_SECRET"] = "test-secret"
os.environ["ADMIN_TOKEN"] = "test-admin"
os.environ["PUBLIC_API_URL"] = "https://api.test"

#: FLOWPLAY_TEST_FIRESTORE=1 roda a suíte inteira no modo Firestore, contra um Firestore falso em memória.
FIRESTORE_MODE = os.getenv("FLOWPLAY_TEST_FIRESTORE") == "1"
if FIRESTORE_MODE:
    os.environ["FIREBASE_CREDENTIALS_JSON"] = '{"type": "service_account"}'
    os.environ["FIRESTORE_CACHE_URL"] = f"sqlite:///{_tmp}/cache.db"
else:
    os.environ.pop("FIREBASE_CREDENTIALS_JSON", None)
    os.environ.pop("FIREBASE_CREDENTIALS_PATH", None)

from fastapi.testclient import TestClient  # noqa: E402

from app import store  # noqa: E402
from app.main import app  # noqa: E402

from .fake_firestore import FakeFirestore  # noqa: E402

FAKE_DB = FakeFirestore()
if FIRESTORE_MODE:
    store.client_factory = lambda: FAKE_DB


@pytest.fixture(scope="session")
def client():
    with TestClient(app) as c:
        yield c


@pytest.fixture
def fake_db():
    return FAKE_DB


@pytest.fixture(scope="session")
def token(client):
    r = client.post("/api/v1/auth/login", json={"email": "teste@flowplay.com.br", "password": "flowplay123"})
    assert r.status_code == 200, r.text
    return r.json()["access_token"]


@pytest.fixture
def auth(token):
    return {"Authorization": f"Bearer {token}"}
