#!/usr/bin/env node
/*
 * ICONES — converte SVG em VectorDrawable do Android.
 *
 * Comando (a partir de qualquer pasta; o caminho é relativo a este arquivo):
 *   node ferramentas/icones.mjs
 *
 * Entradas:
 *   - Phosphor: node_modules/@phosphor-icons/core/assets/{regular,fill,duotone}/
 *     viewBox 256, fill="currentColor". opacity="0.2" vira android:fillAlpha="0.2".
 *   - Botões do controle: laboratorio/v2/botoes/{xbox,playstation,nintendo}/{a,b,x,y,menu,l,r}.svg
 *     64x64 sem viewBox. Recorte igual ao de laboratorio/v2/icones.js: "7 7 50 50"
 *     (l e r: "6 6 52 52"). O VectorDrawable não tem deslocamento de viewBox, então o
 *     recorte vira viewport 50/52 mais um <group> com translate -7/-6.
 *
 * Saída: android/app/src/main/res/drawable/
 *   ph_<nome>[_fill|_duotone].xml   24dp, fillColor #FFFFFFFF (a cor real vem da Compose)
 *   bt_<controle>_<botao>.xml       26dp, fillType nonZero (igual ao padrão do SVG)
 *
 * Falha com código 1 se um ícone pedido não existir ou se o SVG usar algo que este
 * conversor não cobre (transform, máscara, estilo, elementos fora de svg/path/g/defs).
 * Não altera package.json e não apaga arquivos.
 */
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const RAIZ = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const SAIDA = join(RAIZ, 'android/app/src/main/res/drawable');
const PHOSPHOR = join(RAIZ, 'node_modules/@phosphor-icons/core/assets');
const BOTOES = join(RAIZ, 'laboratorio/v2/botoes');

const ANDROID_NS = 'xmlns:android="http://schemas.android.com/apk/res/android"';
const COR = '#FFFFFFFF';

const PHOSPHOR_ICONES = {
  regular: ['house', 'compass', 'books', 'gear-six', 'magnifying-glass', 'play', 'download-simple', 'arrows-clockwise', 'trash', 'github-logo', 'dots-three', 'x', 'check', 'caret-right', 'caret-down', 'arrow-left', 'arrow-square-out', 'thumbs-up', 'thumbs-down', 'hand-palm', 'swap', 'clock', 'info', 'backspace', 'warning-circle', 'funnel-simple', 'plus', 'stack', 'wifi-slash', 'key', 'hard-drives'],
  fill: ['house', 'compass', 'books', 'gear-six', 'play', 'seal-check', 'warning-circle', 'hourglass-medium', 'prohibit', 'thumbs-up', 'thumbs-down', 'hand-palm', 'question', 'memory', 'stack'],
  duotone: ['arrows-clockwise', 'file-arrow-up', 'hard-drives', 'game-controller', 'pulse', 'cpu', 'stack', 'memory', 'device-mobile', 'android-logo', 'wrench', 'package', 'wifi-slash', 'magnifying-glass', 'shield-check', 'download-simple'],
};
const SUFIXO = { regular: '', fill: '-fill', duotone: '-duotone' };
const CONTROLES = ['xbox', 'playstation', 'nintendo'];
const BOTOES_LISTA = ['a', 'b', 'x', 'y', 'menu', 'l', 'r'];

const COMANDOS = 'MmLlHhVvCcSsQqTtAaZz';
const ARGUMENTOS = { M: 2, L: 2, H: 1, V: 1, C: 6, S: 4, Q: 4, T: 2, A: 7, Z: 0 };
const NUMERO = /[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?/y;
const PROIBIDOS = ['transform', 'clip-path', 'clip-rule', 'fill-rule', 'mask', 'style', 'class', 'stroke-width'];

/* Lê o SVG e devolve os atributos de cada <path>. Recusa o que não sabe converter. */
function lerSvg(caminho) {
  if (!existsSync(caminho)) throw new Error(`arquivo não existe: ${relative(RAIZ, caminho)}`);
  const svg = readFileSync(caminho, 'utf8');
  for (const m of svg.matchAll(/<([a-zA-Z][\w:-]*)\b/g)) {
    if (!['svg', 'path', 'g', 'defs'].includes(m[1])) throw new Error(`${relative(RAIZ, caminho)}: elemento não suportado <${m[1]}>`);
  }
  for (const nome of PROIBIDOS) {
    if (new RegExp(`\\s${nome}=`).test(svg)) throw new Error(`${relative(RAIZ, caminho)}: atributo não suportado "${nome}"`);
  }
  const paths = [...svg.matchAll(/<path\b([^>]*?)\/?>/g)].map((m) => atributos(m[1]));
  if (paths.length === 0) throw new Error(`${relative(RAIZ, caminho)}: nenhum <path>`);
  return { svg, paths };
}

function atributos(texto) {
  return Object.fromEntries([...texto.matchAll(/([\w:-]+)="([^"]*)"/g)].map((m) => [m[1], m[2]]));
}

/*
 * Converte d="..." em lista de [comando, argumentos] com comando explícito em cada segmento.
 * Trata números colados (".5.5", "-.45"), repetição implícita (após M vira L) e flags de arco
 * compactas ("a8,8,0,0,1-8,8" e "0 01"), em que large-arc e sweep são um caractere cada.
 */
function analisar(d, origem) {
  const saida = [];
  const n = d.length;
  let i = 0;
  let cmd = null;
  const erro = (msg) => new Error(`${relative(RAIZ, origem)}: ${msg} na posição ${i} de "${d.slice(0, 40)}..."`);
  const pular = () => {
    while (i < n && /[\s,]/.test(d[i])) i++;
  };
  const numero = () => {
    pular();
    NUMERO.lastIndex = i;
    const m = NUMERO.exec(d);
    if (!m) throw erro('número esperado');
    i = NUMERO.lastIndex;
    return Number(m[0]);
  };
  const flag = () => {
    pular();
    const c = d[i];
    if (c !== '0' && c !== '1') throw erro('flag de arco deve ser 0 ou 1');
    i++;
    return Number(c);
  };

  for (;;) {
    pular();
    if (i >= n) break;
    const c = d[i];
    if (/[A-Za-z]/.test(c)) {
      if (!COMANDOS.includes(c)) throw erro(`comando desconhecido "${c}"`);
      i++;
      cmd = c;
      if (cmd === 'Z' || cmd === 'z') {
        saida.push([cmd, []]);
        continue;
      }
    } else if (cmd === null || cmd === 'Z' || cmd === 'z') {
      throw erro('número sem comando');
    }
    const letra = cmd.toUpperCase();
    const args = [];
    for (let j = 0; j < ARGUMENTOS[letra]; j++) {
      args.push(letra === 'A' && (j === 3 || j === 4) ? flag() : numero());
    }
    saida.push([cmd, args]);
    if (cmd === 'M') cmd = 'L';
    else if (cmd === 'm') cmd = 'l';
  }
  return saida;
}

const fmt = (x) => {
  const v = Number(x.toFixed(6));
  return Object.is(v, -0) ? '0' : String(v);
};

function converterPath(d, origem) {
  return analisar(d, origem)
    .map(([c, a]) => c + a.map(fmt).join(' '))
    .join(' ');
}

function vetorPhosphor(paths, origem) {
  const itens = paths.map((p) => {
    for (const k of Object.keys(p)) {
      if (!['d', 'opacity', 'fill'].includes(k)) throw new Error(`${relative(RAIZ, origem)}: atributo de path não suportado "${k}"`);
    }
    if (p.fill !== undefined && p.fill !== 'currentColor') throw new Error(`${relative(RAIZ, origem)}: fill inesperado "${p.fill}"`);
    const alfa = p.opacity === undefined ? '' : `\n        android:fillAlpha="${p.opacity}"`;
    return `    <path\n        android:fillColor="${COR}"${alfa}\n        android:pathData="${converterPath(p.d, origem)}" />`;
  });
  return cabecalho(origem) + `<vector ${ANDROID_NS}\n    android:width="24dp"\n    android:height="24dp"\n    android:viewportWidth="256"\n    android:viewportHeight="256">\n${itens.join('\n')}\n</vector>\n`;
}

function vetorBotao(paths, origem, largo) {
  const corte = largo ? 52 : 50;
  const desloc = largo ? -6 : -7;
  const itens = paths.map((p) => {
    for (const k of Object.keys(p)) {
      if (!['d', 'fill', 'stroke'].includes(k)) throw new Error(`${relative(RAIZ, origem)}: atributo de path não suportado "${k}"`);
    }
    if (p.fill !== undefined && p.fill !== '#FFFFFF') throw new Error(`${relative(RAIZ, origem)}: fill inesperado "${p.fill}"`);
    if (p.stroke !== undefined && p.stroke !== 'none') throw new Error(`${relative(RAIZ, origem)}: stroke inesperado "${p.stroke}"`);
    return `        <path\n            android:fillColor="${COR}"\n            android:fillType="nonZero"\n            android:pathData="${converterPath(p.d, origem)}" />`;
  });
  return cabecalho(origem) + `<vector ${ANDROID_NS}\n    android:width="26dp"\n    android:height="26dp"\n    android:viewportWidth="${corte}"\n    android:viewportHeight="${corte}">\n    <group\n        android:translateX="${desloc}"\n        android:translateY="${desloc}">\n${itens.join('\n')}\n    </group>\n</vector>\n`;
}

function cabecalho(origem) {
  return `<?xml version="1.0" encoding="utf-8"?>\n<!-- Gerado por ferramentas/icones.mjs a partir de ${relative(RAIZ, origem)}. Não editar à mão. -->\n`;
}

function main() {
  const gerados = [];

  for (const [peso, nomes] of Object.entries(PHOSPHOR_ICONES)) {
    for (const nome of nomes) {
      const origem = join(PHOSPHOR, peso, `${nome}${SUFIXO[peso]}.svg`);
      const { svg, paths } = lerSvg(origem);
      if (!svg.includes('viewBox="0 0 256 256"')) throw new Error(`${relative(RAIZ, origem)}: viewBox esperado "0 0 256 256"`);
      const sufixoPeso = peso === 'regular' ? '' : `_${peso}`;
      gerados.push([`ph_${nome.replaceAll('-', '_')}${sufixoPeso}.xml`, vetorPhosphor(paths, origem)]);
    }
  }

  for (const controle of CONTROLES) {
    for (const botao of BOTOES_LISTA) {
      const origem = join(BOTOES, controle, `${botao}.svg`);
      const { paths } = lerSvg(origem);
      const largo = botao === 'l' || botao === 'r';
      gerados.push([`bt_${controle}_${botao}.xml`, vetorBotao(paths, origem, largo)]);
    }
  }

  mkdirSync(SAIDA, { recursive: true });
  let bytes = 0;
  for (const [nome, xml] of gerados) {
    writeFileSync(join(SAIDA, nome), xml);
    bytes += Buffer.byteLength(xml);
  }
  console.log(`${gerados.length} VectorDrawables em ${relative(RAIZ, SAIDA)} (${bytes} bytes)`);
}

try {
  main();
} catch (e) {
  console.error(`icones.mjs: ${e.message}`);
  process.exit(1);
}
