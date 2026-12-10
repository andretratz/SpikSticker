"""Banco SQLite do catálogo (troque por Postgres quando crescer)."""
from __future__ import annotations

import json
import sqlite3
from dataclasses import dataclass, field
from pathlib import Path

DEFAULT_PATH = Path(__file__).resolve().parent.parent / "catalog.db"

# Fontes e licenças liberadas na versão com anúncios (uso comercial).
# Igual a core/SourcePolicy.kt no app: mantenha os dois em sincronia.
NON_COMMERCIAL_SOURCES = {"freesound"}
COMMERCIAL_LICENSES = {"cc0", "pdm", "by", "by-sa", "cc-by", "cc-by-sa"}
LICENSE_CHECKED_SOURCES = {"openverse"}


@dataclass
class Sound:
    id: str
    title: str
    source: str
    page_url: str
    audio_url: str
    duration_sec: float | None = None
    region: str | None = None
    tags: list[str] = field(default_factory=list)
    license: str = "unknown"
    author: str | None = None

    def to_api(self) -> dict:
        return {
            "id": self.id,
            "title": self.title,
            "source": self.source,
            "pageUrl": self.page_url,
            "audioUrl": self.audio_url,
            "durationSec": self.duration_sec,
            "region": self.region,
            "tags": self.tags,
            "license": self.license,
            "author": self.author,
        }


SCHEMA = """
CREATE TABLE IF NOT EXISTS sounds (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    source TEXT NOT NULL,
    page_url TEXT NOT NULL,
    audio_url TEXT NOT NULL,
    duration_sec REAL,
    region TEXT,
    tags TEXT NOT NULL DEFAULT '[]',
    license TEXT NOT NULL DEFAULT 'unknown',
    author TEXT,
    hidden INTEGER NOT NULL DEFAULT 0,
    updated_at TEXT NOT NULL DEFAULT (datetime('now'))
);
CREATE VIRTUAL TABLE IF NOT EXISTS sounds_fts USING fts5(id UNINDEXED, title, tags, tokenize='unicode61 remove_diacritics 2');
CREATE TABLE IF NOT EXISTS reports (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sound_id TEXT NOT NULL,
    reason TEXT NOT NULL,
    created_at TEXT NOT NULL DEFAULT (datetime('now'))
);
"""


def connect(path: str | Path = DEFAULT_PATH) -> sqlite3.Connection:
    conn = sqlite3.connect(str(path), check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.executescript(SCHEMA)
    return conn


def upsert(conn: sqlite3.Connection, sounds: list[Sound]) -> int:
    for s in sounds:
        conn.execute(
            """INSERT INTO sounds (id, title, source, page_url, audio_url, duration_sec, region, tags, license, author)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
               ON CONFLICT(id) DO UPDATE SET title=excluded.title, page_url=excluded.page_url,
                 audio_url=excluded.audio_url, duration_sec=excluded.duration_sec,
                 region=COALESCE(excluded.region, sounds.region), tags=excluded.tags,
                 license=excluded.license, author=excluded.author, updated_at=datetime('now')""",
            (s.id, s.title, s.source, s.page_url, s.audio_url, s.duration_sec, s.region,
             json.dumps(s.tags, ensure_ascii=False), s.license, s.author),
        )
        conn.execute("DELETE FROM sounds_fts WHERE id = ?", (s.id,))
        conn.execute("INSERT INTO sounds_fts (id, title, tags) VALUES (?, ?, ?)", (s.id, s.title, " ".join(s.tags)))
    conn.commit()
    return len(sounds)


def _row(r: sqlite3.Row) -> Sound:
    return Sound(r["id"], r["title"], r["source"], r["page_url"], r["audio_url"], r["duration_sec"],
                 r["region"], json.loads(r["tags"]), r["license"], r["author"])


def _fts_query(q: str) -> str:
    words = [w for w in "".join(c if c.isalnum() else " " for c in q).split() if w]
    return " ".join(f'"{w}"*' for w in words)


def search(conn: sqlite3.Connection, q: str, use: str = "all", region: str | None = None,
           limit: int = 50) -> tuple[list[Sound], int]:
    where = ["s.hidden = 0"]
    params: list = []
    fts = _fts_query(q)
    if fts:
        where.append("s.id IN (SELECT id FROM sounds_fts WHERE sounds_fts MATCH ?)")
        params.append(fts)
    if region:
        where.append("s.region = ?")
        params.append(region)
    if use == "commercial":
        where.append(f"s.source NOT IN ({','.join('?' * len(NON_COMMERCIAL_SOURCES))})")
        params += sorted(NON_COMMERCIAL_SOURCES)
        where.append(
            f"(s.source NOT IN ({','.join('?' * len(LICENSE_CHECKED_SOURCES))}) "
            f"OR lower(s.license) IN ({','.join('?' * len(COMMERCIAL_LICENSES))}))"
        )
        params += sorted(LICENSE_CHECKED_SOURCES) + sorted(COMMERCIAL_LICENSES)
    sql_where = " AND ".join(where)
    total = conn.execute(f"SELECT count(*) FROM sounds s WHERE {sql_where}", params).fetchone()[0]
    rows = conn.execute(f"SELECT s.* FROM sounds s WHERE {sql_where} ORDER BY s.title LIMIT ?",
                        params + [max(1, min(limit, 200))]).fetchall()
    return [_row(r) for r in rows], total


def report(conn: sqlite3.Connection, sound_id: str, reason: str) -> bool:
    """Registra a denúncia e esconde o som na hora, até alguém revisar."""
    cur = conn.execute("UPDATE sounds SET hidden = 1 WHERE id = ?", (sound_id,))
    if cur.rowcount == 0:
        return False
    conn.execute("INSERT INTO reports (sound_id, reason) VALUES (?, ?)", (sound_id, reason[:500]))
    conn.commit()
    return True
