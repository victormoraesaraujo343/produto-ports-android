#!/usr/bin/env bash
# Gera os sons e põe em android/app/src/main/assets/sons/<conjunto>/<som>.ogg  (precisa de numpy e ffmpeg)
set -euo pipefail
aqui="$(cd "$(dirname "$0")" && pwd)"; saida="$aqui/../../android/app/src/main/assets/sons"; t="$(mktemp -d)"; trap 'rm -rf "$t"' EXIT
python3 "$aqui/gerar.py" "$t" >/dev/null
for f in "$t"/*.wav; do
  n="$(basename "$f" .wav)"; mkdir -p "$saida/${n%%-*}"
  ffmpeg -v error -y -i "$f" -map_metadata -1 -fflags +bitexact -flags:a +bitexact -c:a libvorbis -q:a 5 "$saida/${n%%-*}/${n#*-}.ogg"
done
