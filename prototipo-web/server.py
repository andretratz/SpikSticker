"""
AudioStick - servidor local opcional.

Serve a página index.html e expõe /extract?url=... que usa o yt-dlp para baixar
só o áudio de um link (YouTube, Instagram, TikTok, links diretos etc.).

Requisitos:  pip install yt-dlp   e   ffmpeg instalado no PATH
Uso:         python server.py      e abra http://localhost:8000

Roda apenas em 127.0.0.1 (seu computador). Use somente conteúdo que você tem
direito de usar; muitos sites proíbem download nos termos de uso.
"""
import http.server
import os
import shutil
import subprocess
import sys
import tempfile
import urllib.parse

HERE = os.path.dirname(os.path.abspath(__file__))
PORT = int(os.environ.get("PORT", "8000"))
MAX_SECONDS = 600  # recusa mídias com mais de 10 minutos


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **kw):
        super().__init__(*a, directory=HERE, **kw)

    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        if parsed.path != "/extract":
            return super().do_GET()
        url = urllib.parse.parse_qs(parsed.query).get("url", [""])[0]
        if not url.lower().startswith(("http://", "https://")):
            return self._text(400, "Link inválido.")
        if not _has_module("yt_dlp"):
            return self._text(500, "yt-dlp não está instalado. Rode: pip install yt-dlp")
        tmp = tempfile.mkdtemp(prefix="audiostick_")
        try:
            cmd = [sys.executable, "-m", "yt_dlp", "--no-playlist", "-x",
                   "--audio-format", "mp3", "--audio-quality", "5",
                   "--match-filter", f"duration <=? {MAX_SECONDS}",
                   "-o", os.path.join(tmp, "%(title).60s.%(ext)s"), "--", url]
            r = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
            files = [f for f in os.listdir(tmp) if f.endswith(".mp3")]
            if r.returncode != 0 or not files:
                msg = (r.stderr or r.stdout or "").strip().splitlines()[-1:] or ["sem detalhes"]
                return self._text(502, "Não consegui extrair o áudio: " + msg[0])
            path = os.path.join(tmp, files[0])
            with open(path, "rb") as fh:
                data = fh.read()
            self.send_response(200)
            self.send_header("Content-Type", "audio/mpeg")
            self.send_header("Content-Length", str(len(data)))
            self.send_header("X-Filename", urllib.parse.quote(files[0]))
            self.end_headers()
            self.wfile.write(data)
        except subprocess.TimeoutExpired:
            self._text(504, "Demorou demais para baixar.")
        finally:
            shutil.rmtree(tmp, ignore_errors=True)

    def _text(self, code, msg):
        body = msg.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


def _has_module(name):
    import importlib.util
    return importlib.util.find_spec(name) is not None


if __name__ == "__main__":
    print(f"AudioStick em http://localhost:{PORT}  (Ctrl+C para sair)")
    http.server.ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
