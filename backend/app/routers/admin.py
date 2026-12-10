from __future__ import annotations

from dataclasses import asdict
from collections.abc import Iterable, Iterator
from typing import Annotated, Optional

import httpx
from fastapi import APIRouter, Depends, File, Form, HTTPException, UploadFile, status
from sqlmodel import Session

from ..config import settings
from ..db import get_session
from ..m3u import import_m3u
from ..security import require_admin

router = APIRouter(prefix="/admin", tags=["admin"], dependencies=[Depends(require_admin)])


CHUNK = 64 * 1024
MAX_LINE = 64 * 1024


def _too_large() -> HTTPException:
    mb = settings.m3u_max_bytes / (1024 * 1024)
    return HTTPException(status.HTTP_413_REQUEST_ENTITY_TOO_LARGE, detail=f"Lista M3U grande demais (limite de {mb:g} MB).")


def _decode_line(raw: bytes) -> str:
    """UTF-8 por padrão; listas antigas em Latin-1 caem no fallback linha a linha."""
    try:
        return raw.decode("utf-8")
    except UnicodeDecodeError:
        return raw.decode("latin-1")


def iter_lines(chunks: Iterable[bytes]) -> Iterator[str]:
    """Quebra um fluxo de bytes em linhas de texto, guardando na memória no máximo um bloco + uma linha."""
    buf, total = b"", 0
    for chunk in chunks:
        total += len(chunk)
        if total > settings.m3u_max_bytes:
            raise _too_large()
        buf += chunk
        *lines, buf = buf.split(b"\n")
        for line in lines:
            yield _decode_line(line)
        if len(buf) > MAX_LINE:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Arquivo M3U inválido: linha longa demais.")
    if buf:
        yield _decode_line(buf)


def _file_chunks(file: UploadFile) -> Iterator[bytes]:
    file.file.seek(0)
    while chunk := file.file.read(CHUNK):
        yield chunk


def _url_chunks(url: str) -> Iterator[bytes]:
    if not url.lower().startswith(("http://", "https://")):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="A URL precisa começar com http:// ou https://.")
    try:
        with httpx.Client(timeout=20, follow_redirects=True) as client, client.stream("GET", url) as resp:
            resp.raise_for_status()
            length = resp.headers.get("content-length", "")
            if length.isdigit() and int(length) > settings.m3u_max_bytes:
                raise _too_large()
            yield from resp.iter_bytes(CHUNK)
    except httpx.HTTPError as exc:
        raise HTTPException(status.HTTP_502_BAD_GATEWAY, detail=f"Não foi possível baixar a lista: {exc}") from exc


@router.post("/import-m3u")
def import_m3u_endpoint(
    session: Annotated[Session, Depends(get_session)],
    url: Annotated[Optional[str], Form(description="URL http(s) de uma lista .m3u/.m3u8")] = None,
    file: Annotated[Optional[UploadFile], File(description="Arquivo .m3u/.m3u8")] = None,
) -> dict:
    """Importa uma lista M3U (URL ou upload multipart) e cria/atualiza filmes, séries/episódios e canais.

    A lista é lida em streaming, linha a linha, e gravada em lotes de M3U_BATCH_SIZE entradas: o uso de
    memória não depende do tamanho do arquivo (importante nos 512 MB do Render Free).
    """
    if (url is None) == (file is None):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Envie exatamente um: url ou file.")
    if file is not None:
        if file.size is not None and file.size > settings.m3u_max_bytes:
            raise _too_large()
        chunks = _file_chunks(file)
    else:
        chunks = _url_chunks(url)
    report = import_m3u(session, iter_lines(chunks), batch_size=settings.m3u_batch_size)
    return {"ok": True, **asdict(report)}
