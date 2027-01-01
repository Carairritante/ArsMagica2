#!/usr/bin/env python3
"""Servidor HTTP local leve para o pré-visualizador Three.js das cenas AMCinematics.

Uso:
    python3 tools/cinematics/preview/serve.py [--port 8765]

Depois abra http://127.0.0.1:8765/tools/cinematics/preview/ no navegador.
"""
import argparse
import http.server
import json
import os
import socketserver
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[3]
SCENES_DIR = REPO_ROOT / "src" / "main" / "resources" / "assets" / "amcinematics" / "scenes"


class PreviewHandler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(REPO_ROOT), **kwargs)

    def do_GET(self):
        if self.path == "/api/scenes" or self.path.startswith("/api/scenes?"):
            names = sorted(p.name for p in SCENES_DIR.glob("*.json")) if SCENES_DIR.is_dir() else []
            payload = json.dumps({
                "scenes": names,
                "scenesBase": "/src/main/resources/assets/amcinematics/scenes/",
                "orathionMesh": "/src/main/resources/assets/arsmagica2/models/orathion.bin.gz",
            }).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)
            return
        if self.path == "/" or self.path == "":
            self.send_response(302)
            self.send_header("Location", "/tools/cinematics/preview/")
            self.end_headers()
            return
        super().do_GET()

    def end_headers(self):
        if self.path.endswith(".json") or self.path.endswith(".js") or self.path.endswith(".html"):
            self.send_header("Cache-Control", "no-store")
        super().end_headers()


def main():
    parser = argparse.ArgumentParser(description="Servidor local do pré-visualizador Three.js AMCinematics")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    os.chdir(REPO_ROOT)
    socketserver.TCPServer.allow_reuse_address = True
    with socketserver.TCPServer((args.host, args.port), PreviewHandler) as httpd:
        url = f"http://{args.host}:{args.port}/tools/cinematics/preview/"
        print(f"AMCinematics Preview ativo em {url}")
        print("Ctrl+C para encerrar.")
        try:
            httpd.serve_forever()
        except KeyboardInterrupt:
            print("\nEncerrado.")


if __name__ == "__main__":
    main()
