"""Coletores de cada fonte. Todos devolvem só metadados + links; nada de áudio é baixado aqui.

Regras para todo coletor de site (scraping):
  - respeitar robots.txt e esperar DELAY_SEC entre requisições;
  - User-Agent identificando o projeto;
  - poucas páginas por execução.
"""
from __future__ import annotations

import html
import re
import time
import urllib.robotparser
from urllib.parse import urljoin, urlparse

import httpx

from .db import Sound

USER_AGENT = "SpikStickerCatalogBot/0.1 (+metadados apenas)"
DELAY_SEC = 3.0


class PoliteClient:
    def __init__(self, delay: float = DELAY_SEC, client: httpx.Client | None = None):
        self.delay = delay
        self.client = client or httpx.Client(headers={"User-Agent": USER_AGENT}, timeout=20, follow_redirects=True)
        self._robots: dict[str, urllib.robotparser.RobotFileParser] = {}
        self._last = 0.0

    def allowed(self, url: str) -> bool:
        base = "{0.scheme}://{0.netloc}".format(urlparse(url))
        rp = self._robots.get(base)
        if rp is None:
            rp = urllib.robotparser.RobotFileParser()
            try:
                r = self.client.get(base + "/robots.txt")
                rp.parse(r.text.splitlines() if r.status_code == 200 else [])
            except httpx.HTTPError:
                rp.parse([])
            self._robots[base] = rp
        return rp.can_fetch(USER_AGENT, url)

    def get(self, url: str, **kw) -> httpx.Response:
        if not self.allowed(url):
            raise PermissionError(f"robots.txt não permite: {url}")
        wait = self._last + self.delay - time.monotonic()
        if wait > 0:
            time.sleep(wait)
        self._last = time.monotonic()
        r = self.client.get(url, **kw)
        r.raise_for_status()
        return r


# ---------------- Myinstants (scraping) ----------------
# Conferido no site real em 10/12/2026 (1 página BR e 1 EUA). Se o site mudar o HTML,
# o teste tests/test_catalog.py continua passando: confira rodando o crawl de verdade.

MYINSTANTS = "https://www.myinstants.com"
MYINSTANTS_INDEX = {"br": "/pt/index/br/", "us": "/en/index/us/"}

_PLAY = re.compile(r"""play\(\s*['"](?P<mp3>/media/sounds/[^'"]+)['"]""")
_LINK = re.compile(r"""<a[^>]+href=["'](?P<href>/[a-z]{2}/instant/[^"']+)["'][^>]*class=["'][^"']*instant-link[^"']*["'][^>]*>(?P<title>.*?)</a>""", re.S)
_BLOCK = re.compile(r"""<div[^>]+class=["'][^"']*\binstant\b[^"']*["'][^>]*>(?P<body>.*?)(?=<div[^>]+class=["'][^"']*\binstant\b|\Z)""", re.S)


def parse_myinstants(page_html: str, region: str | None) -> list[Sound]:
    out: list[Sound] = []
    for block in _BLOCK.finditer(page_html):
        body = block.group("body")
        mp3, link = _PLAY.search(body), _LINK.search(body)
        if not (mp3 and link):
            continue
        slug = link.group("href").rstrip("/").rsplit("/", 1)[-1]
        title = html.unescape(re.sub(r"<[^>]+>", "", link.group("title"))).strip()
        out.append(Sound(
            id=f"myinstants:{slug}",
            title=title,
            source="myinstants",
            page_url=urljoin(MYINSTANTS, link.group("href")),
            audio_url=urljoin(MYINSTANTS, mp3.group("mp3")),
            region=region,
            tags=["meme"],
        ))
    return out


def crawl_myinstants(client: PoliteClient, region: str, pages: int = 1) -> list[Sound]:
    found: list[Sound] = []
    for page in range(1, pages + 1):
        url = f"{MYINSTANTS}{MYINSTANTS_INDEX[region]}?page={page}"
        found += parse_myinstants(client.get(url).text, region)
    return found


def crawl_myinstants_search(client: PoliteClient, query: str, region: str | None = "br", pages: int = 1) -> list[Sound]:
    """Busca no Myinstants (para adicionar memes pedidos que não estão nas listas populares)."""
    lang = "en" if region == "us" else "pt"
    found: list[Sound] = []
    for page in range(1, pages + 1):
        r = client.get(f"{MYINSTANTS}/{lang}/search/", params={"name": query, "page": page})
        found += parse_myinstants(r.text, region)
    return found


# ---------------- Openverse (API oficial, Creative Commons) ----------------

OPENVERSE = "https://api.openverse.org/v1/audio/"


def parse_openverse(data: dict) -> list[Sound]:
    out = []
    for r in data.get("results", []):
        if not r.get("url"):
            continue
        dur = r.get("duration")
        out.append(Sound(
            id=f"openverse:{r['id']}",
            title=r.get("title") or "sem título",
            source="openverse",
            page_url=r.get("foreign_landing_url") or r["url"],
            audio_url=r["url"],
            duration_sec=dur / 1000 if dur else None,
            tags=[t["name"] for t in r.get("tags") or [] if t.get("name")][:10],
            license=(r.get("license") or "unknown").lower(),
            author=r.get("creator"),
        ))
    return out


def crawl_openverse(client: PoliteClient, query: str, pages: int = 1) -> list[Sound]:
    found: list[Sound] = []
    for page in range(1, pages + 1):
        r = client.get(OPENVERSE, params={"q": query, "page": page, "page_size": 20})
        found += parse_openverse(r.json())
    return found


# ---------------- Freesound (API oficial; grátis só para uso não comercial) ----------------

FREESOUND = "https://freesound.org/apiv2/search/text/"
_FS_LICENSES = {
    "creative commons 0": "cc0",
    "attribution": "by",
    "attribution noncommercial": "by-nc",
    "sampling+": "sampling+",
}


def _fs_license(url_or_name: str) -> str:
    s = (url_or_name or "").lower()
    if "publicdomain/zero" in s:
        return "cc0"
    if "by-nc" in s:
        return "by-nc"
    if "licenses/by/" in s:
        return "by"
    return _FS_LICENSES.get(s, "unknown")


def parse_freesound(data: dict) -> list[Sound]:
    out = []
    for r in data.get("results", []):
        preview = (r.get("previews") or {}).get("preview-hq-mp3")
        if not preview:
            continue
        out.append(Sound(
            id=f"freesound:{r['id']}",
            title=r.get("name") or "sem título",
            source="freesound",
            page_url=r.get("url") or f"https://freesound.org/s/{r['id']}/",
            audio_url=preview,
            duration_sec=r.get("duration"),
            tags=(r.get("tags") or [])[:10],
            license=_fs_license(r.get("license", "")),
            author=r.get("username"),
        ))
    return out


def crawl_freesound(client: PoliteClient, query: str, token: str, pages: int = 1) -> list[Sound]:
    found: list[Sound] = []
    for page in range(1, pages + 1):
        r = client.get(FREESOUND, params={
            "query": query, "page": page, "page_size": 30, "token": token,
            "filter": "duration:[0 TO 15]",
            "fields": "id,name,url,previews,duration,license,username,tags",
        })
        found += parse_freesound(r.json())
    return found
