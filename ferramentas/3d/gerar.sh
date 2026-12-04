#!/usr/bin/env bash
# Modela as peças no Blender (flatpak) e põe o resultado no app. Uso: ferramentas/3d/gerar.sh
set -euo pipefail
raiz=$(cd "$(dirname "$0")/../.." && pwd); saida=${SAIDA_3D:-$HOME/.cache/ports-3d}; res=$raiz/android/app/src/main
mkdir -p "$saida" "$res/assets/3d" "$res/res/drawable-nodpi"
flatpak run --filesystem=home org.blender.Blender -b -P "$raiz/ferramentas/3d/pecas.py" -- "$saida"
cp "$saida"/*.bin "$saida"/matcap_*.png "$res/assets/3d/"
for f in "$saida"/imagens/{cartucho,cartao,cd,capinha}_{escuro,claro}.png "$saida"/imagens/luz_*.png; do
  magick "$f" -define webp:alpha-quality=95 -quality 92 "$res/res/drawable-nodpi/peca_$(basename "$f" .png).webp"
done
