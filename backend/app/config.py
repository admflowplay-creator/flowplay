"""Configuração por variáveis de ambiente (com padrões seguros para desenvolvimento local)."""
from __future__ import annotations

import os
import secrets
import tempfile
import warnings
from dataclasses import dataclass, field


def _list(name: str, default: str) -> list[str]:
    return [v.strip() for v in os.getenv(name, default).split(",") if v.strip()]


DEV_ADMIN_TOKEN = "flowplay-admin-2026"


def _admin_token() -> str:
    value = os.getenv("ADMIN_TOKEN")
    if value:
        return value
    warnings.warn(
        f"ADMIN_TOKEN não definido: usando a chave de desenvolvimento '{DEV_ADMIN_TOKEN}'. Defina ADMIN_TOKEN em produção.",
        stacklevel=2,
    )
    return DEV_ADMIN_TOKEN


def _secret(name: str) -> str:
    value = os.getenv(name)
    if value:
        return value
    # Sem segredo configurado: gera um por processo (tokens deixam de valer ao reiniciar).
    warnings.warn(f"{name} não definido: usando um valor aleatório só para desenvolvimento.", stacklevel=2)
    return secrets.token_urlsafe(32)


def _cache_url() -> str:
    path = os.path.join(tempfile.gettempdir(), "flowplay-firestore-cache.db").replace("\\", "/")
    return os.getenv("FIRESTORE_CACHE_URL", f"sqlite:///{path}")


@dataclass(frozen=True)
class Settings:
    database_url: str = os.getenv("DATABASE_URL", "sqlite:///./flowplay.db")
    #: Credencial de conta de serviço do Firebase: conteúdo JSON (ou o mesmo JSON em base64) ou caminho do arquivo.
    #: Com uma delas definida, o Cloud Firestore passa a ser o banco e o SQLite vira só cache local.
    firebase_credentials_json: str = os.getenv("FIREBASE_CREDENTIALS_JSON", "").strip()
    firebase_credentials_path: str = os.getenv("FIREBASE_CREDENTIALS_PATH", "").strip()
    #: Cache local (SQLite) recriado a partir do Firestore a cada inicialização. Nunca usa DATABASE_URL,
    #: para não apagar um banco SQLite de verdade.
    firestore_cache_url: str = field(default_factory=_cache_url)
    jwt_secret: str = field(default_factory=lambda: _secret("JWT_SECRET"))
    jwt_algorithm: str = "HS256"
    jwt_expires_minutes: int = int(os.getenv("JWT_EXPIRES_MINUTES", str(60 * 24 * 7)))
    #: Chave do header X-Admin-Token exigida por /api/v1/admin/* (padrão de desenvolvimento, com aviso no log).
    admin_token: str = field(default_factory=_admin_token)
    #: Origens liberadas no CORS (web local por padrão). Apps Android não dependem de CORS.
    cors_origins: list[str] = field(
        default_factory=lambda: _list("CORS_ORIGINS", "http://localhost:5173,http://127.0.0.1:5173")
    )
    #: Prefixo das imagens com caminho relativo ("/media/x.jpg"). Vazio = o cliente resolve no próprio host.
    media_base_url: str = os.getenv("MEDIA_BASE_URL", "").rstrip("/")
    #: Fuso usado para a grade ao vivo.
    timezone: str = os.getenv("TIMEZONE", "America/Sao_Paulo")
    seed_user_email: str = os.getenv("SEED_USER_EMAIL", "teste@flowplay.com.br")
    seed_user_password: str = os.getenv("SEED_USER_PASSWORD", "flowplay123")
    #: Endereço público desta API (usado no link rastreável do QR Code do Pause Ad).
    public_api_url: str = os.getenv("PUBLIC_API_URL", "http://localhost:8000").rstrip("/")
    partners_url: str = os.getenv("PARTNERS_URL", "https://flowplay.com.br/parceiros")
    m3u_max_bytes: int = int(os.getenv("M3U_MAX_BYTES", str(10 * 1024 * 1024)))
    #: Entradas M3U por lote (cada lote é gravado e liberado da memória antes do próximo).
    m3u_batch_size: int = int(os.getenv("M3U_BATCH_SIZE", "500"))

    @property
    def use_firestore(self) -> bool:
        return bool(self.firebase_credentials_json or self.firebase_credentials_path)

    @property
    def engine_url(self) -> str:
        return self.firestore_cache_url if self.use_firestore else self.database_url


settings = Settings()
