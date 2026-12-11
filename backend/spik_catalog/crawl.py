"""Linha de comando para alimentar o catálogo.

Exemplos:
  python -m spik_catalog.crawl myinstants --region br --pages 2
  python -m spik_catalog.crawl myinstants --region br --query "naruto feriado"   # busca no site
  python -m spik_catalog.crawl openverse --query meme
  FREESOUND_TOKEN=... python -m spik_catalog.crawl freesound --query "meme"
"""
from __future__ import annotations

import argparse
import os
import sys

from . import db, sources


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(prog="spik_catalog.crawl")
    p.add_argument("source", choices=["myinstants", "openverse", "freesound"])
    p.add_argument("--region", choices=["br", "us"], default="br")
    p.add_argument("--query", default=None)
    p.add_argument("--pages", type=int, default=1)
    p.add_argument("--db", default=os.environ.get("SPIK_DB", str(db.DEFAULT_PATH)))
    a = p.parse_args(argv)

    client = sources.PoliteClient()
    if a.source == "myinstants":
        if a.query:
            found = sources.crawl_myinstants_search(client, a.query, a.region, a.pages)
        else:
            found = sources.crawl_myinstants(client, a.region, a.pages)
    elif a.source == "openverse":
        found = sources.crawl_openverse(client, a.query or "meme", a.pages)
    else:
        token = os.environ.get("FREESOUND_TOKEN")
        if not token:
            print("Defina FREESOUND_TOKEN (chave da API do Freesound).", file=sys.stderr)
            return 2
        found = sources.crawl_freesound(client, a.query or "meme", token, a.pages)

    n = db.upsert(db.connect(a.db), found)
    print(f"{n} sons salvos de {a.source}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
