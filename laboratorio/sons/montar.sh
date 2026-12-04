#!/usr/bin/env bash
# Gera os sons e monta a página de escolha num arquivo só. Uso: montar.sh <saida.html>  (precisa de numpy e ffmpeg)
set -euo pipefail
aqui="$(cd "$(dirname "$0")" && pwd)"; saida="$(realpath -m "$1")"; t="$(mktemp -d)"; trap 'rm -rf "$t"' EXIT
python3 "$aqui/gerar.py" "$t" >/dev/null
for f in "$t"/*.wav; do ffmpeg -v error -y -i "$f" -c:a libvorbis -q:a 5 "${f%.wav}.ogg"; done
python3 - "$aqui" "$t" "$saida" <<'P'
import base64, json, sys
from pathlib import Path
aqui, t, saida = map(Path, sys.argv[1:])
b64 = lambda p: base64.b64encode(p.read_bytes()).decode()
h = (aqui / "pagina.html").read_text()
for p in ("cartucho", "cartao", "capinha", "cd"):
    h = h.replace(f"%{p}%", "data:image/webp;base64," + b64(aqui / f"../../android/app/src/main/res/drawable-nodpi/peca_{p}_escuro.webp"))
saida.write_text(h.replace("%sons%", json.dumps({f.stem: b64(f) for f in sorted(t.glob("*.ogg"))})))
P
