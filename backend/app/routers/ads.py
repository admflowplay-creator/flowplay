from __future__ import annotations

import random
from typing import Annotated, Literal, Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from fastapi.responses import RedirectResponse
from pydantic import BaseModel
from sqlmodel import Session, col, or_, select

from ..catalog import ad_destination, ad_out
from ..db import get_session
from ..models import AdEvent, PauseAd
from ..security import Principal, current_principal

router = APIRouter(prefix="/ads", tags=["ads"])

Platform = Literal["web", "android_tv", "android_mobile"]
EventType = Literal["impression", "scan", "click", "close", "resume"]


@router.get("/pause")
def pause_ad(
    session: Annotated[Session, Depends(get_session)],
    principal: Annotated[Principal, Depends(current_principal)],
    exclude_id: Optional[str] = Query(None, description="Campanha exibida na pausa anterior (não repete em seguida)"),
    platform: Optional[Platform] = None,
) -> dict:
    """Sorteia uma campanha ativa (da rede ou do revendedor do usuário), diferente da anterior."""
    stmt = select(PauseAd).where(PauseAd.active == True)  # noqa: E712
    if principal.reseller_id is not None:
        stmt = stmt.where(or_(col(PauseAd.reseller_id).is_(None), PauseAd.reseller_id == principal.reseller_id))
    else:
        stmt = stmt.where(col(PauseAd.reseller_id).is_(None))
    ads = session.exec(stmt).all()
    if not ads:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Nenhuma campanha ativa.")
    pool = [a for a in ads if a.id != exclude_id] or ads
    return ad_out(random.choice(pool), platform)


class AdEventIn(BaseModel):
    ad_id: str
    event_type: EventType
    platform: Platform


@router.post("/events", status_code=status.HTTP_201_CREATED)
def ad_event(
    body: AdEventIn,
    session: Annotated[Session, Depends(get_session)],
    principal: Annotated[Principal, Depends(current_principal)],
) -> dict:
    """Registra impressões, escaneamentos do QR, cliques, fechamentos e retomadas."""
    if session.get(PauseAd, body.ad_id) is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Campanha não encontrada.")
    ev = AdEvent(ad_id=body.ad_id, event_type=body.event_type, platform=body.platform, user_id=principal.user_id)
    session.add(ev)
    session.commit()
    return {"id": ev.id, "ok": True}


@router.get("/r/{ad_id}", include_in_schema=True, response_class=RedirectResponse, status_code=status.HTTP_302_FOUND)
def qr_redirect(
    ad_id: str,
    session: Annotated[Session, Depends(get_session)],
    p: Optional[Platform] = Query(None, description="Plataforma onde o QR foi exibido"),
) -> RedirectResponse:
    """Destino do QR Code: registra o escaneamento e redireciona para a página da campanha."""
    ad = session.get(PauseAd, ad_id)
    if ad is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, detail="Campanha não encontrada.")
    session.add(AdEvent(ad_id=ad.id, event_type="scan", platform=p or "unknown"))
    session.commit()
    return RedirectResponse(ad_destination(ad, p), status_code=status.HTTP_302_FOUND)
