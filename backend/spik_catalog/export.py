"""Exporta o catálogo para um JSON que vai embutido no app (busca offline).

  python -m spik_catalog.export ../app/src/main/assets/catalog.json
"""
from __future__ import annotations

import json
import os
import sys

from . import db


def main(argv: list[str] | None = None) -> int:
    argv = argv if argv is not None else sys.argv[1:]
    out = argv[0] if argv else "catalog.json"
    conn = db.connect(os.environ.get("SPIK_DB", db.DEFAULT_PATH))
    items, _ = db.search(conn, "", limit=10_000)
    items = [s for s in items if not s.id.startswith("teste:")]
    with open(out, "w", encoding="utf-8") as f:
        json.dump({"items": [s.to_api() for s in items], "total": len(items)}, f, ensure_ascii=False, indent=0)
    print(f"{len(items)} sons exportados para {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
