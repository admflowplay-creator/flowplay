"""Senhas (Passlib, PBKDF2-SHA256) e tokens JWT (PyJWT)."""
from __future__ import annotations

import hmac
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from typing import Annotated, Optional

import jwt
from fastapi import Depends, Header, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from passlib.context import CryptContext
from sqlmodel import Session

from .config import settings
from .db import get_session
from .models import Reseller, User

_pwd = CryptContext(schemes=["pbkdf2_sha256"], deprecated="auto")
_bearer = HTTPBearer(auto_error=False)


def hash_password(password: str) -> str:
    return _pwd.hash(password)


def verify_password(password: str, password_hash: str) -> bool:
    return _pwd.verify(password, password_hash)


def create_token(*, subject: str, reseller_id: int, guest: bool) -> str:
    now = datetime.now(timezone.utc)
    payload = {
        "sub": subject,
        "rid": reseller_id,
        "guest": guest,
        "iat": now,
        "exp": now + timedelta(minutes=settings.jwt_expires_minutes),
    }
    return jwt.encode(payload, settings.jwt_secret, algorithm=settings.jwt_algorithm)


@dataclass
class Principal:
    """Quem está chamando: usuário logado, convidado ou anônimo (sem token)."""

    reseller_id: Optional[int] = None
    user: Optional[User] = None
    guest: bool = False

    @property
    def user_id(self) -> Optional[int]:
        return self.user.id if self.user else None


def _unauthorized(detail: str) -> HTTPException:
    return HTTPException(status.HTTP_401_UNAUTHORIZED, detail=detail, headers={"WWW-Authenticate": "Bearer"})


def current_principal(
    creds: Annotated[Optional[HTTPAuthorizationCredentials], Depends(_bearer)],
    session: Annotated[Session, Depends(get_session)],
) -> Principal:
    """Token opcional: sem token, o acesso é anônimo (catálogo público). Token inválido = 401."""
    if creds is None:
        return Principal()
    try:
        data = jwt.decode(creds.credentials, settings.jwt_secret, algorithms=[settings.jwt_algorithm])
    except jwt.ExpiredSignatureError as exc:
        raise _unauthorized("Sessão expirada. Entre novamente.") from exc
    except jwt.InvalidTokenError as exc:
        raise _unauthorized("Token inválido.") from exc
    if data.get("guest"):
        return Principal(reseller_id=data.get("rid"), guest=True)
    user = session.get(User, int(data["sub"])) if str(data.get("sub", "")).isdigit() else None
    if user is None:
        raise _unauthorized("Usuário não encontrado.")
    reseller = session.get(Reseller, user.reseller_id)
    if reseller is None or not reseller.active:
        raise HTTPException(status.HTTP_403_FORBIDDEN, detail="Revendedor inativo.")
    return Principal(reseller_id=user.reseller_id, user=user)


def require_user(principal: Annotated[Principal, Depends(current_principal)]) -> Principal:
    if principal.user is None:
        raise _unauthorized("Entre com sua conta para usar este recurso.")
    return principal


def require_admin(x_admin_token: Annotated[Optional[str], Header()] = None) -> None:
    if not x_admin_token or not hmac.compare_digest(x_admin_token.encode(), settings.admin_token.encode()):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, detail="X-Admin-Token inválido.")
