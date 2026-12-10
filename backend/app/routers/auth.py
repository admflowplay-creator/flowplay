from __future__ import annotations

from datetime import datetime, timezone
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, status
from pydantic import BaseModel, model_validator
from sqlmodel import Session, select

from ..db import get_session
from ..models import Reseller, User
from ..security import Principal, create_token, require_user, verify_password
from ..text import initial

router = APIRouter(prefix="/auth", tags=["auth"])

DEFAULT_RESELLER_SLUG = "nexus-flow-oficial"


class LoginIn(BaseModel):
    email: Optional[str] = None
    password: Optional[str] = None
    guest: bool = False
    #: Revendedor do app (white label). Sem ele, o convidado entra no revendedor padrão.
    reseller_slug: Optional[str] = None

    @model_validator(mode="after")
    def _check(self) -> "LoginIn":
        if not self.guest and (not self.email or not self.password):
            raise ValueError("Informe e-mail e senha, ou guest: true.")
        return self


def plan_status(user: User) -> str:
    expires = user.expires_at
    if expires and expires.tzinfo is None:
        expires = expires.replace(tzinfo=timezone.utc)
    if user.plan_status == "ativo" and expires and expires < datetime.now(timezone.utc):
        return "expirado"
    return user.plan_status


def user_out(user: Optional[User], reseller: Reseller) -> dict:
    if user is None:
        return {
            "name": "Convidado", "email": None, "initial": initial(None, guest=True), "guest": True,
            "plan_name": None, "plan_status": "convidado", "plan_label": "Modo convidado • sem assinatura",
            "expires_at": None, "reseller_name": reseller.name,
        }
    status_ = plan_status(user)
    return {
        "name": user.name, "email": user.email, "initial": initial(user.name, user.email), "guest": False,
        "plan_name": user.plan_name, "plan_status": status_,
        "plan_label": f"{user.plan_name} • {status_}" if user.plan_name else status_,
        "expires_at": user.expires_at.isoformat() if user.expires_at else None,
        "reseller_name": reseller.name,
    }


@router.post("/login")
def login(body: LoginIn, session: Annotated[Session, Depends(get_session)]) -> dict:
    if body.guest:
        slug = body.reseller_slug or DEFAULT_RESELLER_SLUG
        reseller = session.exec(select(Reseller).where(Reseller.slug == slug, Reseller.active == True)).first()  # noqa: E712
        if reseller is None:
            raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Revendedor não encontrado.")
        token = create_token(subject="guest", reseller_id=reseller.id, guest=True)
        return {"access_token": token, "token_type": "bearer", "user": user_out(None, reseller)}

    user = session.exec(select(User).where(User.email == body.email.strip().lower())).first()
    if user is None or not verify_password(body.password, user.password_hash):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, detail="E-mail ou senha inválidos.")
    reseller = session.get(Reseller, user.reseller_id)
    if reseller is None or not reseller.active:
        raise HTTPException(status.HTTP_403_FORBIDDEN, detail="Revendedor inativo. Fale com o seu provedor.")
    token = create_token(subject=str(user.id), reseller_id=reseller.id, guest=False)
    return {"access_token": token, "token_type": "bearer", "user": user_out(user, reseller)}


@router.get("/me")
def me(principal: Annotated[Principal, Depends(require_user)], session: Annotated[Session, Depends(get_session)]) -> dict:
    return user_out(principal.user, session.get(Reseller, principal.reseller_id))
