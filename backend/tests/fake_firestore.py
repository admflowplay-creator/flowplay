"""Firestore falso em memória: só a parte da API usada por app.store (coleções, lotes, filtros ==, count)."""
from __future__ import annotations

import copy
from datetime import datetime
from types import SimpleNamespace
from typing import Any

ALLOWED = (type(None), bool, int, float, str, datetime)


def _check(value: Any, path: str) -> None:
    if isinstance(value, list):
        for i, v in enumerate(value):
            _check(v, f"{path}[{i}]")
    elif isinstance(value, dict):
        for k, v in value.items():
            _check(v, f"{path}.{k}")
    elif not isinstance(value, ALLOWED):
        raise TypeError(f"Firestore não aceita {type(value).__name__} em {path}")
    if isinstance(value, datetime) and value.tzinfo is None:
        raise TypeError(f"datetime sem fuso em {path}")


class Snapshot:
    def __init__(self, ref: "DocRef", data: dict | None):
        self.reference, self.id, self._data = ref, ref.id, data

    @property
    def exists(self) -> bool:
        return self._data is not None

    def to_dict(self) -> dict | None:
        return copy.deepcopy(self._data)


class DocRef:
    def __init__(self, db: "FakeFirestore", collection: str, doc_id: str):
        self._db, self._collection, self.id = db, collection, doc_id

    def _store(self) -> dict:
        return self._db.data.setdefault(self._collection, {})

    def set(self, data: dict) -> None:
        _check(data, f"{self._collection}/{self.id}")
        self._store()[self.id] = copy.deepcopy(data)
        self._db.writes += 1

    def update(self, data: dict) -> None:
        _check(data, f"{self._collection}/{self.id}")
        self._store()[self.id].update(copy.deepcopy(data))
        self._db.writes += 1

    def delete(self) -> None:
        self._store().pop(self.id, None)
        self._db.writes += 1

    def get(self) -> Snapshot:
        self._db.reads += 1
        return Snapshot(self, self._store().get(self.id))


class Query:
    def __init__(self, db: "FakeFirestore", collection: str, filters=(), limit: int | None = None):
        self._db, self._collection, self._filters, self._limit = db, collection, list(filters), limit

    def where(self, *, filter) -> "Query":  # noqa: A002  (mesmo nome da API real)
        assert filter.op_string == "==", "o fake só entende =="
        return Query(self._db, self._collection, [*self._filters, (filter.field_path, filter.value)], self._limit)

    def limit(self, n: int) -> "Query":
        return Query(self._db, self._collection, self._filters, n)

    def select(self, _fields) -> "Query":
        return self

    def _matches(self) -> list[tuple[str, dict]]:
        rows = [
            (doc_id, data)
            for doc_id, data in self._db.data.get(self._collection, {}).items()
            if all(data.get(f) == v for f, v in self._filters)
        ]
        return rows[: self._limit] if self._limit is not None else rows

    def stream(self):
        for doc_id, data in self._matches():
            self._db.reads += 1
            yield Snapshot(DocRef(self._db, self._collection, doc_id), data)

    def count(self, alias: str = "count"):
        query = self

        class _Agg:
            def get(self_inner):
                query._db.reads += 1
                return [[SimpleNamespace(alias=alias, value=len(query._matches()))]]

        return _Agg()


class CollectionRef(Query):
    def __init__(self, db: "FakeFirestore", name: str):
        super().__init__(db, name)

    def document(self, doc_id: str) -> DocRef:
        return DocRef(self._db, self._collection, doc_id)


class Batch:
    def __init__(self, db: "FakeFirestore"):
        self._db, self._ops = db, []

    def set(self, ref: DocRef, data: dict) -> None:
        self._ops.append((ref.set, data))

    def update(self, ref: DocRef, data: dict) -> None:
        self._ops.append((ref.update, data))

    def delete(self, ref: DocRef) -> None:
        self._ops.append((ref.delete, None))

    def commit(self) -> None:
        assert len(self._ops) <= 500, "o Firestore recusa lotes com mais de 500 operações"
        if self._db.fail_next_commit:
            self._db.fail_next_commit = False
            raise RuntimeError("Firestore indisponível (simulado)")
        for op, data in self._ops:
            op(data) if data is not None else op()
        self._ops = []


class FakeFirestore:
    def __init__(self) -> None:
        self.data: dict[str, dict[str, dict]] = {}
        self.reads = 0
        self.writes = 0
        self.fail_next_commit = False

    def collection(self, name: str) -> CollectionRef:
        return CollectionRef(self, name)

    def batch(self) -> Batch:
        return Batch(self)

    def docs(self, name: str) -> dict[str, dict]:
        return self.data.get(name, {})
