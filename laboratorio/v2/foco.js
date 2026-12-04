/* FOCO — controle, teclado e toque.
   O foco existe só com controle. Ao tocar, o anel e os botões desenhados somem;
   ao voltar pro controle, o foco reaparece onde estava (P-17, P-18, P-23). */
const raiz = document.documentElement;
let atual = null, acoes = {};
const lembrado = new Map();

export const entrada = (e) => { if (raiz.dataset.entrada !== e) raiz.dataset.entrada = e; };
const camada = () => [...document.querySelectorAll("[data-camada]")].at(-1);
const visiveis = (c) => [...c.querySelectorAll("[data-foco]")].filter((e) => e.offsetParent && !e.disabled);

export function focar(el, rolar = true) {
  if (!el) return;
  atual?.classList.remove("focado");
  atual = el; el.classList.add("focado");
  el.focus({ preventScroll: true });
  if (!el.closest(".trilho")) lembrado.set(el.closest("[data-memoria]")?.dataset.memoria, el.dataset.foco);
  if (rolar) el.scrollIntoView({ block: "nearest", inline: "nearest", behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
  acoes.focou?.(el);
}
export function focarInicial() {
  const c = camada(), area = c.querySelector("[data-memoria]") ?? c, id = lembrado.get(area.dataset?.memoria);
  focar(area.querySelector(`[data-foco="${id}"]`) ?? area.querySelector("[data-primeiro]") ?? visiveis(area)[0], false);
}
export const focoAtual = () => (atual?.isConnected ? atual : null);

function mover(dir) {
  if (!focoAtual()) return focarInicial();
  const c = camada(), a = atual.getBoundingClientRect(), h = dir === "esq" || dir === "dir", s = dir === "dir" || dir === "baixo" ? 1 : -1;
  let melhor, nota = Infinity;
  for (const el of visiveis(c)) {
    if (el === atual) continue;
    /* deitado o trilho fica ao lado (só ←→ entra nele); em pé fica embaixo (só ↑↓) */
    if (h === !!el.closest(".empe") && !!el.closest(".trilho") !== !!atual.closest(".trilho")) continue;
    const r = el.getBoundingClientRect();
    /* distância entre as bordas no sentido do movimento; folga pro lado custa mais */
    const frente = h ? (s > 0 ? r.left - a.right : a.left - r.right) : s > 0 ? r.top - a.bottom : a.top - r.bottom;
    if (frente < -4) continue;
    const lado = h ? Math.max(0, r.top - a.bottom, a.top - r.bottom) : Math.max(0, r.left - a.right, a.left - r.right);
    const centro = h ? Math.abs(r.top + r.height / 2 - a.top - a.height / 2) : Math.abs(r.left + r.width / 2 - a.left - a.width / 2);
    /* numa fileira, esquerda e direita não pulam de linha */
    if (h && lado > 0) continue;
    /* quem divide mais borda com o atual ganha de quem só está mais centrado */
    const junto = h ? Math.min(a.bottom, r.bottom) - Math.max(a.top, r.top) : Math.min(a.right, r.right) - Math.max(a.left, r.left);
    const n = Math.max(0, frente) + lado * 3 + (centro - Math.max(0, junto)) * 0.15;
    if (n < nota) { nota = n; melhor = el; }
  }
  if (!melhor) return;
  /* entrar no trilho cai na seção atual; sair volta pro último item da tela */
  if (melhor.closest(".trilho") && !atual.closest(".trilho")) melhor = c.querySelector(".trilho .ativa") ?? melhor;
  else if (atual.closest(".trilho") && !melhor.closest(".trilho")) return focarInicial();
  focar(melhor);
}
function apertar(b) {
  entrada("controle");
  if (["cima", "baixo", "esq", "dir"].includes(b)) return mover(b);
  if (b === "a") { const el = focoAtual(); if (!el) return focarInicial(); el.classList.add("apertado"); setTimeout(() => el.classList.remove("apertado"), 120); return el.click(); }
  acoes[b]?.(focoAtual());
}
const teclas = { ArrowUp: "cima", ArrowDown: "baixo", ArrowLeft: "esq", ArrowRight: "dir", Enter: "a", Escape: "b", Backspace: "b", x: "x", y: "y", q: "l", e: "r", o: "menu" };

export function iniciarFoco(a) {
  acoes = a;
  addEventListener("keydown", (e) => {
    const b = teclas[e.key] ?? teclas[e.key.toLowerCase()];
    if (!b || e.ctrlKey || e.metaKey || e.altKey || e.target.closest?.(".lab")) return;
    e.preventDefault(); apertar(b);
  });
  /* toque: o dedo manda; segurar meio segundo abre as opções */
  let relogio, segurou = false, x0, y0;
  addEventListener("pointerdown", (e) => {
    if (e.target.closest(".lab")) return;
    entrada("toque"); segurou = false; x0 = e.clientX; y0 = e.clientY;
    const el = e.target.closest("[data-opcoes]");
    if (el) relogio = setTimeout(() => { segurou = true; navigator.vibrate?.(12); acoes.menu?.(el); }, 480);
  });
  addEventListener("pointermove", (e) => { if (Math.hypot(e.clientX - x0, e.clientY - y0) > 10) clearTimeout(relogio); });
  for (const t of ["pointerup", "pointercancel"]) addEventListener(t, () => clearTimeout(relogio));
  addEventListener("click", (e) => { if (segurou) { e.stopPropagation(); e.preventDefault(); segurou = false; } }, true);
  addEventListener("contextmenu", (e) => { if (e.target.closest(".tela")) e.preventDefault(); });

  /* controle de verdade: repete ao segurar o direcional (380 ms, depois a cada 90 ms) */
  const mapa = { 0: "a", 1: "b", 2: "x", 3: "y", 4: "l", 5: "r", 9: "menu", 12: "cima", 13: "baixo", 14: "esq", 15: "dir" };
  const ate = {};
  const ler = (agora) => {
    for (const p of navigator.getGamepads?.() ?? []) {
      if (!p) continue;
      const on = new Set(Object.keys(mapa).filter((i) => p.buttons[i]?.pressed).map((i) => mapa[i]));
      const [x, y] = p.axes;
      if (Math.max(Math.abs(x), Math.abs(y)) > 0.55) on.add(Math.abs(x) > Math.abs(y) ? (x > 0 ? "dir" : "esq") : y > 0 ? "baixo" : "cima");
      for (const b of new Set(Object.values(mapa))) {
        const k = `${p.index}${b}`;
        if (!on.has(b)) { delete ate[k]; continue; }
        const repete = ["cima", "baixo", "esq", "dir"].includes(b);
        if (!(k in ate)) { ate[k] = agora + 380; document.dispatchEvent(new CustomEvent("controle", { detail: p.id })); apertar(b); }
        else if (repete && agora >= ate[k]) { ate[k] = agora + 90; apertar(b); }
      }
    }
    requestAnimationFrame(ler);
  };
  requestAnimationFrame(ler);
}
