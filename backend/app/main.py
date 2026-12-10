"""Flow Play API (Uma Divisão Nexus Flow): backend MVP para Web, Android TV e Android Mobile."""
from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from sqlmodel import Session

from . import store
from .config import settings
from .db import engine, init_db
from .routers import admin, admin_manage, ads, auth, catalog, channels, home
from .seed import seed_if_empty


@asynccontextmanager
async def lifespan(_: FastAPI):
    if store.init():
        logging.getLogger("flowplay").warning("Banco: Cloud Firestore (cache local em %s)", settings.engine_url)
        store.bootstrap(engine, seed_if_empty)
    else:
        init_db()
        with Session(engine) as session:
            seed_if_empty(session)
    yield


app = FastAPI(
    title="Flow Play API",
    description="Uma Divisão Nexus Flow • catálogo, canais ao vivo, conta e Pause Ads.",
    version="0.1.0",
    lifespan=lifespan,
)

# Web (Vite) e apps. Apps Android nativos não passam por CORS; liberar origens extras via CORS_ORIGINS.
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins,
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

API = "/api/v1"
for r in (auth.router, home.router, catalog.router, channels.router, ads.router, admin.router, admin_manage.router):
    app.include_router(r, prefix=API)


@app.api_route("/health", methods=["GET", "HEAD"], tags=["meta"])
def health() -> dict:
    """Público e sem acesso ao banco: serve para monitor de uptime (anti-hibernação) e health check do Render."""
    return {"status": "ok", "db": store.backend_name()}
