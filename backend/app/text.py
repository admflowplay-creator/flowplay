"""Utilitários de texto: busca sem acentos, iniciais e slugs."""
from __future__ import annotations

import re
import unicodedata


def normalize(text: str | None) -> str:
    """Minúsculas e sem acentos: "Ficção" -> "ficcao"."""
    if not text:
        return ""
    decomposed = unicodedata.normalize("NFD", text)
    return "".join(c for c in decomposed if unicodedata.category(c) != "Mn").lower().strip()


def search_index(*parts: str | None) -> str:
    """Texto indexado: palavras normalizadas com um espaço antes de cada uma (" duna parte dois")."""
    words = re.split(r"[^a-z0-9]+", normalize(" ".join(p for p in parts if p)))
    return "".join(f" {w}" for w in words if w)


def search_terms(q: str | None) -> list[str]:
    """Termos da busca, já no formato " termo": casam pelo início das palavras ("acao" não acha "estacao")."""
    return [f" {w}" for w in re.split(r"[^a-z0-9]+", normalize(q)) if w]


def initial(name: str | None, email: str | None = None, guest: bool = False) -> str:
    """Inicial do avatar: "C" para convidado; senão a primeira letra do nome (ou do e-mail)."""
    if guest:
        return "C"
    source = normalize((name or "").strip() or (email or "").strip())
    return source[:1].upper() or "C"


def slugify(text: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", normalize(text)).strip("-") or "item"
