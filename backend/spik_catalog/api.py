"""API do catálogo. Rode com: uvicorn spik_catalog.api:app --port 8000"""
from __future__ import annotations

import os
from typing import Literal

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

from . import db

app = FastAPI(title="SpikSticker catálogo")
_conn = db.connect(os.environ.get("SPIK_DB", db.DEFAULT_PATH))


class ReportIn(BaseModel):
    sound_id: str
    reason: str


@app.get("/health")
def health() -> dict:
    return {"ok": True}


@app.get("/search")
def search(q: str = "", use: Literal["all", "commercial"] = "all", region: str | None = None, limit: int = 50) -> dict:
    items, total = db.search(_conn, q, use=use, region=region, limit=max(1, min(limit, 200)))
    return {"items": [s.to_api() for s in items], "total": total}


@app.post("/report")
def report(body: ReportIn) -> dict:
    if not db.report(_conn, body.sound_id, body.reason):
        raise HTTPException(404, "som não encontrado")
    return {"ok": True}
