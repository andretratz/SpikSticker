from fastapi.testclient import TestClient

from spik_catalog import db, sources
from spik_catalog.db import Sound

# HTML de exemplo escrito à mão no formato esperado do Myinstants (não copiado do site).
MYINSTANTS_SAMPLE = """
<div class="instant">
  <div class="circle small-button-background" style="background-color:#00FF00"></div>
  <button class="small-button" onclick="play('/media/sounds/ta-pegando-fogo.mp3', 'loader-1', 'ta-pegando-fogo-1')"></button>
  <a href="/pt/instant/ta-pegando-fogo-bicho-12345/" class="instant-link link-secondary">T&aacute; pegando fogo, bicho!</a>
</div>
<div class="instant">
  <button class="small-button" onclick="play('/media/sounds/bruh.mp3', 'loader-2', 'bruh')"></button>
  <a href="/pt/instant/bruh-6789/" class="instant-link">Bruh</a>
</div>
<div class="instant"><a href="/pt/instant/sem-audio/" class="instant-link">Sem áudio</a></div>
"""


def test_parse_myinstants():
    items = sources.parse_myinstants(MYINSTANTS_SAMPLE, "br")
    assert [i.title for i in items] == ["Tá pegando fogo, bicho!", "Bruh"]
    assert items[0].id == "myinstants:ta-pegando-fogo-bicho-12345"
    assert items[0].audio_url == "https://www.myinstants.com/media/sounds/ta-pegando-fogo.mp3"
    assert items[0].region == "br"


def test_parse_openverse_and_freesound():
    ov = sources.parse_openverse({"results": [{
        "id": "abc", "title": "Laugh", "url": "https://cdn/x.mp3", "foreign_landing_url": "https://src/x",
        "duration": 2500, "license": "BY-NC", "creator": "ana", "tags": [{"name": "laugh"}]}]})
    assert ov[0].license == "by-nc" and ov[0].duration_sec == 2.5
    fs = sources.parse_freesound({"results": [{
        "id": 1, "name": "boing", "previews": {"preview-hq-mp3": "https://fs/1.mp3"}, "duration": 1.2,
        "license": "http://creativecommons.org/publicdomain/zero/1.0/", "username": "bob", "tags": ["boing"]}]})
    assert fs[0].license == "cc0" and fs[0].audio_url == "https://fs/1.mp3"


def _seed(conn):
    db.upsert(conn, [
        Sound("myinstants:a", "Tá pegando fogo bicho", "myinstants", "p", "a", region="br", tags=["faustão"]),
        Sound("myinstants:b", "Bruh", "myinstants", "p", "b", region="us"),
        Sound("freesound:1", "Bruh boing", "freesound", "p", "c", license="cc0"),
        Sound("openverse:1", "Bruh laugh", "openverse", "p", "d", license="by-nc"),
        Sound("openverse:2", "Bruh cc0", "openverse", "p", "e", license="cc0"),
    ])


def test_search_policy(tmp_path):
    conn = db.connect(tmp_path / "t.db")
    _seed(conn)
    all_ids = {s.id for s in db.search(conn, "bruh")[0]}
    assert all_ids == {"myinstants:b", "freesound:1", "openverse:1", "openverse:2"}
    com_ids = {s.id for s in db.search(conn, "bruh", use="commercial")[0]}
    assert com_ids == {"myinstants:b", "openverse:2"}
    # busca sem acento e por tag
    assert [s.id for s in db.search(conn, "ta pegando")[0]] == ["myinstants:a"]
    assert [s.id for s in db.search(conn, "faustao")[0]] == ["myinstants:a"]
    assert [s.id for s in db.search(conn, "", region="br")[0]] == ["myinstants:a"]


def test_api_and_report(tmp_path, monkeypatch):
    from spik_catalog import api
    conn = db.connect(tmp_path / "api.db")
    _seed(conn)
    monkeypatch.setattr(api, "_conn", conn)
    c = TestClient(api.app)
    r = c.get("/search", params={"q": "bruh", "use": "commercial"}).json()
    assert r["total"] == 2 and {"id", "audioUrl", "pageUrl", "license"} <= set(r["items"][0])
    assert c.post("/report", json={"sound_id": "myinstants:b", "reason": "direito autoral"}).status_code == 200
    assert c.get("/search", params={"q": "bruh", "use": "commercial"}).json()["total"] == 1
    assert c.post("/report", json={"sound_id": "nao-existe", "reason": "x"}).status_code == 404
