import "@fontsource-variable/onest";
import "./estilo.css";
import { icone, botao } from "./icones.js";
import { JOGOS, jogo, VEREDITO, FRASE, VARIOS } from "./dados.js";
import { iniciarFoco, focar, focarInicial, focoAtual, entrada } from "./foco.js";

const raiz = document.documentElement, $ = (s, c = document) => c.querySelector(s);
const tela = $("#tela");
const SECOES = [["inicio", "Início", "house"], ["descobrir", "Descobrir", "compass"], ["biblioteca", "Biblioteca", "books"], ["ajustes", "Ajustes", "gear-six"]];
const est = { secao: "inicio", jogo: null, destaque: "oot", filtro: "todos", recomp: 0, baixando: null, nota: {}, ajustes: { vibrar: true, sozinho: true, semIA: false } };
const instalados = () => JOGOS.filter((j) => j.instalado);
const mb = (n) => (n >= 1000 ? `${(n / 1000).toFixed(1).replace(".", ",")} GB` : `${n} MB`);

/* ============================================================ peças */
const CASCA = {
  cartucho: '<path class="casca" d="M8 26C8 11 18 4 32 4H88C102 4 112 11 112 26V120a6 6 0 0 1-6 6H102V140a6 6 0 0 1-6 6H24a6 6 0 0 1-6-6V126H14a6 6 0 0 1-6-6Z"/><path class="sulco" d="M38 132v8M49 132v8M60 132v8M71 132v8M82 132v8"/>',
  cartao: '<path class="casca" d="M17 4H91a6 6 0 0 1 4 1.6L108 17.400a6 6 0 0 1 2 4.500V138a8 8 0 0 1-8 8H18a8 8 0 0 1-8-8V12a8 8 0 0 1 7-8Z"/><path class="sulco" d="M22 13H80"/><path class="seta" d="M53 132h14l-7 7.500z"/>',
  disco: '<path class="casca" d="M14 4H106a5 5 0 0 1 5 5V141a5 5 0 0 1-5 5H14a5 5 0 0 1-5-5V9a5 5 0 0 1 5-5Z"/><path class="sulco" d="M17 12V138"/>',
};
const midia = (j, classe = "") => `<span class="midia ${j.forma} ${classe}" style="--tom:${j.tom}" aria-hidden="true">
  <svg viewBox="0 0 120 150">${CASCA[j.forma]}</svg>
  <span class="etiqueta"><b>${j.titulo}</b><small>${j.console}</small>${j.capa ? `<img src="${j.capa}" alt="" loading="lazy" onerror="this.remove()">` : ""}</span></span>`;
const veredito = (v, tam = 20) => `<span class="veredito ${v}">${icone(VEREDITO[v].icone, "fill", tam)}${VEREDITO[v].nome}</span>`;
const bt = ({ foco, texto, ic, peso = "regular", tecla, classe = "", attr = "" }) =>
  `<button class="b ${classe}" data-foco="${foco}" ${attr}>${ic ? icone(ic, peso, 22) : ""}<span>${texto}</span>${tecla ? botao(tecla, 26) : ""}</button>`;
const btIcone = ({ foco, rotulo, ic, attr = "" }) => `<button class="b so-icone" data-foco="${foco}" aria-label="${rotulo}" ${attr}>${icone(ic, "regular", 24)}</button>`;
const dicas = (...l) => `<div class="dicas">${l.map(([b, t]) => `<span>${botao(b, 26)}${t}</span>`).join("")}</div>`;
const segmentos = (id, atual, ops) => `<div class="segmentos" role="radiogroup">${ops.map(([v, n, ic]) => `<button role="radio" aria-checked="${v === atual}" ${v === atual ? "data-primeiro" : ""} data-foco="${id}-${v}" data-seg="${id}" data-v="${v}">${ic ? icone(ic, v === atual ? "fill" : "regular", 20) : ""}${n}</button>`).join("")}</div>`;
const chave = (id, ligado, nome, texto) => `<button class="linha chave" role="switch" aria-checked="${ligado}" data-foco="${id}" data-chave="${id}"><span class="tx"><b>${nome}</b>${texto ? `<small>${texto}</small>` : ""}</span><i class="trilha"><i>${icone("check", "regular", 14)}</i></i></button>`;

/* ============================================================ telas */
const painel = (j) => {
  const r = j.recomps[0];
  return `${midia(j, "grande")}<div class="sobre"><h1>${j.titulo}</h1><p>${j.console}, com ${r.nome}</p>
    <ul class="fatos"><li>${icone("clock", "regular", 18)}${j.tempo}</li>${j.atualizar ? `<li>${icone("arrows-clockwise", "regular", 18)}Atualização disponível</li>` : `<li>${j.quando}</li>`}</ul>
    <div class="acoes">${j.falta
      ? bt({ foco: "jogar", texto: "Escolher arquivo", ic: "play", peso: "fill", classe: "primario", tecla: "a", attr: `data-arquivo="${j.id}"` })
      : bt({ foco: "jogar", texto: "Jogar", ic: "play", peso: "fill", classe: "primario", tecla: "a", attr: `data-jogar="${j.id}"` })}
      ${bt({ foco: "detalhes", texto: "Detalhes", attr: `data-jogo="${j.id}"` })}${btIcone({ foco: "mais", rotulo: "Opções", ic: "dots-three", attr: `data-menu="${j.id}"` })}</div></div>`;
};
const cuidado = (foco, ic, t, s, attr) => `<button class="linha" data-foco="${foco}" ${attr}><span class="selo">${icone(ic, "duotone", 26)}</span><span class="tx"><b>${t}</b><small>${s}</small></span>${icone("caret-right", "regular", 18)}</button>`;

const TELAS = {
  inicio() {
    const at = instalados().filter((j) => j.atualizar), fa = instalados().filter((j) => j.falta);
    return `<div class="inicio"><article class="painel continuar" id="continuar">${painel(jogo(est.destaque))}</article>
      <section class="cuidar"><h2>Precisa de você</h2>
        ${at.length ? cuidado("c-at", "arrows-clockwise", `${at.length} ${at.length > 1 ? "atualizações" : "atualização"}`, at.map((j) => j.titulo).join(", "), 'data-ir="biblioteca"') : ""}
        ${fa.map((j) => cuidado("c-fa", "file-arrow-up", j.titulo, "Falta o arquivo do jogo", `data-arquivo="${j.id}"`)).join("")}
        ${cuidado("c-es", "hard-drives", "41 GB livres", "Espaço no aparelho", 'data-ir="biblioteca"')}</section>
      <section class="estante"><h2>Instalados</h2><div class="fileira">${instalados().map((j) => `<button class="peca ${j.id === est.destaque ? "escolhida" : ""}" ${j.id === "oot" ? "data-primeiro" : ""} data-foco="p-${j.id}" data-peca="${j.id}" data-opcoes="${j.id}" aria-label="${j.titulo}">${midia(j)}</button>`).join("")}
        <button class="peca achar" data-foco="p-mais" data-ir="descobrir">${icone("compass", "regular", 30)}<span>Achar mais jogos</span></button></div></section>
      ${dicas(["y", "Detalhes"], ["menu", "Opções"])}</div>`;
  },
  descobrir() {
    const F = { todos: ["Todos", () => true], vale: ["Vale a pena", (j) => j.v === "vale"], nin: ["Nintendo", (j) => /Nintendo|Switch|Wii|Cube/.test(j.console)], ps: ["PlayStation", (j) => /Play/.test(j.console)], xb: ["Xbox", (j) => /Xbox/.test(j.console)] };
    const l = JOGOS.filter(F[est.filtro][1]).filter((j) => !est.ajustes.semIA || !j.recomps.every((r) => r.ia)).sort((a, b) => !!a.instalado - !!b.instalado);
    return `<div class="descobrir"><div class="barra"><button class="busca" data-foco="busca" data-busca>${icone("magnifying-glass", "regular", 22)}<span>Buscar entre 442 recomps</span>${botao("x", 26)}</button>
        <div class="filtros">${Object.entries(F).map(([k, [n]]) => `<button class="filtro" aria-pressed="${k === est.filtro}" data-foco="f-${k}" data-filtro="${k}">${n}</button>`).join("")}</div></div>
      <div class="rolagem"><section class="varios"><h2>Um app, vários jogos</h2><div class="dupla">${VARIOS.map((a, i) => `<button class="painel multiapp" data-foco="v-${i}" data-app="${i}"><span class="selo maior">${icone("stack", "duotone", 34)}</span><span class="tx"><b>${a.nome}</b><span>${a.texto}</span><small>${a.nota}</small></span>${veredito(a.v)}</button>`).join("")}</div></section>
      <section><h2>Jogos</h2><div class="lista">${l.map((j, i) => `<button class="painel item" ${i ? "" : "data-primeiro"} data-foco="j-${j.id}" data-jogo="${j.id}" data-opcoes="${j.id}">${midia(j, "mini")}<span class="tx"><b>${j.titulo}</b><small>${j.console}, ${j.recomps.length > 1 ? `${j.recomps.length} recomps` : j.recomps[0].nome}</small>${veredito(j.v, 18)}</span>${j.instalado ? `<span class="tem">${icone("check", "regular", 16)}Instalado</span>` : ""}</button>`).join("") || `<p class="vazio">Nenhuma recomp desse console passou nos seus filtros.</p>`}</div></section></div>
      ${dicas(["a", "Abrir"], ["menu", "Opções"])}</div>`;
  },
  biblioteca() {
    const l = instalados(), tot = l.reduce((s, j) => s + j.tam, 0), n = l.filter((j) => j.atualizar).length;
    return `<div class="biblioteca"><div class="cab"><div><h1>Biblioteca</h1><p>${l.length} jogos, ${mb(tot)}</p></div>${n ? bt({ foco: "tudo", texto: `Atualizar ${n}`, ic: "arrows-clockwise", classe: "primario", attr: "data-tudo" }) : ""}</div>
      <div class="espaco" role="img" aria-label="Espaço usado por jogo">${l.map((j) => `<i style="flex:${Math.max(j.tam, 60)};--tom:${j.tom}"></i>`).join("")}</div>
      <div class="rolagem"><div class="tabela">${l.map((j, i) => `<div class="reg"><button class="abre" ${i ? "" : "data-primeiro"} data-foco="b-${j.id}" data-jogo="${j.id}" data-opcoes="${j.id}">${midia(j, "mini")}<span class="tx"><b>${j.titulo}</b><small>${j.recomps[0].nome}</small></span><span class="tam"><i class="cor" style="--tom:${j.tom}"></i>${mb(j.tam)}</span></button>
        ${j.atualizar ? bt({ foco: `a-${j.id}`, texto: "Atualizar", attr: `data-atualizar="${j.id}"` }) : `<span class="ok">${j.falta ? `${icone("warning-circle", "fill", 18)}Falta arquivo` : `${icone("check", "regular", 18)}Em dia`}</span>`}${btIcone({ foco: `m-${j.id}`, rotulo: `Opções de ${j.titulo}`, ic: "dots-three", attr: `data-menu="${j.id}"` })}</div>`).join("")}</div></div>
      ${dicas(["a", "Detalhes"], ["menu", "Opções"])}</div>`;
  },
  ajustes() {
    const a = est.ajustes;
    return `<div class="ajustes"><h1>Ajustes</h1><div class="rolagem colunas"><div>
        <section><h2>Aparência</h2><div class="painel grupo"><div class="linha"><span class="tx"><b>Tema</b></span>${segmentos("tema", raiz.dataset.tema, [["claro", "Claro"], ["escuro", "Escuro"]])}</div>${chave("capas", raiz.dataset.capas === "sim", "Capas dos jogos", "Sem elas, cada jogo usa a própria etiqueta")}</div></section>
        <section><h2>Controle</h2><div class="painel grupo"><div class="linha empilha"><span class="tx"><b>Botões na tela</b></span>${segmentos("botoes", raiz.dataset.botoes, [["xbox", "Xbox"], ["playstation", "PlayStation"], ["nintendo", "Nintendo"]])}</div>${chave("vibrar", a.vibrar, "Vibrar ao confirmar")}</div></section></div><div>
        <section><h2>Recomps</h2><div class="painel grupo">${chave("sozinho", a.sozinho, "Atualizar sozinho", "Só no Wi-Fi")}${chave("semIA", a.semIA, "Esconder feitos com IA")}</div></section>
        <section><h2>Seu aparelho</h2><div class="painel ficha"><div>${icone("game-controller", "duotone", 28)}<b>Odin 2</b></div><div>${icone("cpu", "duotone", 28)}<b>Snapdragon 8 Gen 2</b></div><div>${icone("memory", "duotone", 28)}<b>8 GB de memória</b></div><div>${icone("android-logo", "duotone", 28)}<b>Android 13</b></div></div></section></div></div>${dicas(["a", "Mudar"])}</div>`;
  },
  jogo() {
    const j = jogo(est.jogo), r = j.recomps[est.recomp], b = est.baixando?.id === j.id ? est.baixando : null;
    const fator = (ic, t, v, tom = "") => `<li class="${tom}">${icone(ic, "duotone", 28)}<span><small>${t}</small><b>${v}</b></span></li>`;
    return `<div class="pagina"><div class="lado"><button class="b so-icone voltar" data-foco="voltar" data-voltar aria-label="Voltar">${icone("arrow-left", "regular", 24)}</button>${midia(j, "enorme")}</div>
      <div class="corpo"><header><h1>${j.titulo}</h1>${veredito(j.v, 24)}</header><p class="frase">${FRASE[j.v](r, j.recomps.length)}</p>
        <ul class="painel fatores">${fator("wrench", "Estado", r.estado, r.estado === "Jogável" || r.varios ? "bom" : "meio")}${fator("pulse", "Último avanço", r.quando, "bom")}${fator("game-controller", "No seu Odin 2", "Deve rodar", "bom")}${fator("file-arrow-up", "Arquivo do jogo", j.instalado && !j.falta ? "Já escolhido" : "Você fornece", j.instalado && !j.falta ? "bom" : "")}</ul>
        <div class="recomps" role="radiogroup" aria-label="Recomp">${j.recomps.map((x, i) => `<div class="painel op ${i === est.recomp ? "sel" : ""}"><button role="radio" aria-checked="${i === est.recomp}" data-foco="r-${i}" data-recomp="${i}"><i class="radio"></i><span class="tx"><b>${x.nome}${i === 0 && j.recomps.length > 1 ? "<em>Indicada</em>" : ""}</b><small>${x.varios ? `Roda ${x.varios} jogos com o mesmo app` : `${x.estrelas.toLocaleString("pt-BR")} estrelas, ${mb(x.mb)}`}${x.ia ? ", feita com IA" : ""}</small></span></button>${btIcone({ foco: `g-${i}`, rotulo: `Ver ${x.nome} no GitHub`, ic: "github-logo", attr: `data-git="${x.nome}"` })}</div>`).join("")}</div></div>
      <footer class="rodape">${dicas(["b", "Voltar"], ["menu", "Opções"])}${b
        ? `<div class="baixando" role="progressbar" aria-valuenow="${b.p}"><i style="--p:${b.p / 100}"></i><span>Baixando ${r.nome}</span><b>${b.p}%</b></div>${btIcone({ foco: "cancelar", rotulo: "Cancelar", ic: "x", attr: "data-cancelar data-primeiro" })}`
        : j.instalado
          ? bt({ foco: "principal", texto: j.falta ? "Escolher arquivo" : "Jogar", ic: "play", peso: "fill", classe: "primario largo", tecla: "a", attr: `data-primeiro ${j.falta ? "data-arquivo" : "data-jogar"}="${j.id}"` })
          : bt({ foco: "principal", texto: `Instalar ${r.nome}`, ic: "download-simple", classe: "primario largo", tecla: "a", attr: `data-primeiro data-instalar="${j.id}"` })}</footer></div>`;
  },
};

/* ============================================================ moldura */
function pintar({ manter = false } = {}) {
  const antes = focoAtual()?.dataset.foco, rol = $(".rolagem")?.scrollTop, qual = est.jogo ? "jogo" : est.secao;
  tela.innerHTML = `<div class="app" data-camada="base"><nav class="trilho" aria-label="Seções"><span class="ombro">${botao("l", 32)}</span>${SECOES.map(([id, n, ic]) => `<button data-foco="s-${id}" data-ir="${id}" class="${id === est.secao ? "ativa" : ""}" ${id === est.secao ? 'aria-current="page"' : ""}>${icone(ic, id === est.secao ? "fill" : "regular", 26)}<span>${n}</span></button>`).join("")}<span class="ombro">${botao("r", 32)}</span></nav>
    <main data-memoria="${qual}${est.jogo ?? ""}" class="${manter ? "" : "entra"}">${TELAS[qual]()}</main></div>`;
  if (manter && rol) $(".rolagem").scrollTop = rol;
  const el = manter && antes && tela.querySelector(`[data-foco="${CSS.escape(antes)}"]`);
  el ? focar(el, false) : focarInicial();
}
const ir = (s) => { est.secao = s; est.jogo = null; pintar(); };
const abrir = (id) => { est.jogo = id; est.recomp = 0; pintar(); };
const voltar = () => { if (fechar()) return; if (est.jogo) { est.jogo = null; pintar(); } else if (est.secao !== "inicio") ir("inicio"); };

let relogioAviso;
function aviso(texto, ic = "check") {
  $(".aviso")?.remove();
  tela.insertAdjacentHTML("beforeend", `<div class="aviso" role="status">${icone(ic, "regular", 20)}${texto}</div>`);
  clearTimeout(relogioAviso); relogioAviso = setTimeout(() => $(".aviso")?.remove(), 2600);
}
let origem;
function gaveta(html, rotulo) {
  origem = focoAtual()?.dataset.foco; fechar(true);
  tela.insertAdjacentHTML("beforeend", `<div class="veu" data-camada="gaveta"><section class="gaveta" role="dialog" aria-modal="true" aria-label="${rotulo}" data-memoria="gaveta">${html}</section></div>`);
  focar($(".gaveta .menu [data-primeiro], .gaveta .pergunta [data-primeiro]"), false);
}
function fechar(mudo) {
  const v = $(".veu"); if (!v) return false;
  v.remove(); if (!mudo) { const o = origem && tela.querySelector(`[data-foco="${CSS.escape(origem)}"]`); o ? focar(o, false) : focarInicial(); }
  return true;
}
function opcoes(id) {
  const j = jogo(id); if (!j) return;
  const l = (foco, ic, t, attr, c = "") => `<button class="linha ${c}" data-foco="${foco}" ${attr}>${icone(ic, "regular", 24)}<span class="tx"><b>${t}</b></span></button>`;
  gaveta(`<header>${midia(j, "mini")}<div class="tx"><b>${j.titulo}</b><small>${j.recomps[0].nome}</small></div><button class="b so-icone" data-foco="fechar" data-fechar aria-label="Fechar">${icone("x", "regular", 22)}</button></header>
    <div class="minha"><b>Sua nota</b>${segmentos("nota", est.nota[id], [["sim", "Vale", "thumbs-up"], ["meio", "Médio", "hand-palm"], ["nao", "Não vale", "thumbs-down"]])}</div>
    <div class="menu">${j.instalado && j.atualizar ? l("o-at", "arrows-clockwise", "Atualizar", `data-primeiro data-atualizar="${id}"`) : ""}${l("o-de", "info", "Ver detalhes", `${j.atualizar ? "" : "data-primeiro"} data-jogo="${id}"`)}${j.recomps.length > 1 ? l("o-tr", "swap", "Trocar de recomp", `data-jogo="${id}"`) : ""}${l("o-gi", "github-logo", "Página no GitHub", `data-git="${j.recomps[0].nome}"`)}${j.instalado ? l("o-re", "trash", `Desinstalar e liberar ${mb(j.tam)}`, `data-remover="${id}"`, "perigo") : ""}</div>`, `Opções de ${j.titulo}`);
  gaveta.id = id;
}
function confirmar(id) {
  const j = jogo(id);
  gaveta(`<div class="pergunta">${midia(j)}<h2>Desinstalar ${j.titulo}?</h2><p>${j.recomps[0].nome} sai do aparelho e libera ${mb(j.tam)}. O progresso salvo dentro dele também pode ser apagado.</p>${bt({ foco: "nao", texto: "Manter", classe: "primario", attr: "data-primeiro data-fechar" })}${bt({ foco: "sim", texto: "Desinstalar", ic: "trash", classe: "perigo", attr: `data-tirar="${id}"` })}</div>`, "Desinstalar");
}
function jogar(id) {
  const j = jogo(id);
  tela.insertAdjacentHTML("beforeend", `<div class="abrindo" data-camada="abrindo" role="status">${midia(j, "enorme")}<h1>${j.titulo}</h1><p>Abrindo com ${j.recomps[0].nome}</p></div>`);
  setTimeout(() => { $(".abrindo")?.remove(); focarInicial(); }, 1900);
}
function instalar(id) {
  const b = (est.baixando = { id, p: 0 }); pintar({ manter: true }); focar($("[data-cancelar]"), false);
  b.t = setInterval(() => {
    b.p = Math.min(100, b.p + 4); const el = $(".baixando");
    if (el && est.jogo === id) { $("i", el).style.setProperty("--p", b.p / 100); $("b", el).textContent = `${b.p}%`; el.setAttribute("aria-valuenow", b.p); }
    if (b.p >= 100) { clearInterval(b.t); est.baixando = null; const j = jogo(id); Object.assign(j, { instalado: true, falta: true, tam: j.recomps[est.recomp].mb, tempo: "Ainda não jogou", quando: "Instalado hoje" }); pintar({ manter: true }); aviso(`${j.recomps[est.recomp].nome} instalado. Falta o arquivo do jogo.`); }
  }, 110);
}
const atualizar = (l) => { l.forEach((j) => (j.atualizar = false)); fechar(true); pintar({ manter: true }); aviso(l.length > 1 ? `${l.length} recomps atualizadas` : `${l[0].titulo} atualizado`); };

tela.addEventListener("click", (e) => {
  if (e.target.classList.contains("veu")) return fechar();
  const el = e.target.closest("button"); if (!el) return; const d = el.dataset;
  if (est.ajustes.vibrar) navigator.vibrate?.(8);
  if (raiz.dataset.entrada === "toque") focar(el, false);
  if ("fechar" in d) fechar();
  else if ("voltar" in d) voltar();
  else if (d.ir) ir(d.ir);
  else if (d.jogar) jogar(d.jogar);
  else if (d.arquivo) { const j = jogo(d.arquivo); j.falta = false; pintar({ manter: true }); aviso(`Arquivo de ${j.titulo} escolhido`); }
  else if (d.peca) { const j = jogo(d.peca); if (raiz.dataset.entrada === "controle") return j.falta ? abrir(j.id) : jogar(j.id); destacar(d.peca); }
  else if (d.jogo) { fechar(true); abrir(d.jogo); }
  else if (d.menu) opcoes(d.menu);
  else if (d.filtro) { est.filtro = d.filtro; pintar({ manter: true }); }
  else if (d.recomp) { est.recomp = +d.recomp; pintar({ manter: true }); }
  else if (d.instalar) instalar(d.instalar);
  else if ("cancelar" in d) { clearInterval(est.baixando.t); est.baixando = null; pintar({ manter: true }); }
  else if (d.atualizar) atualizar([jogo(d.atualizar)]);
  else if ("tudo" in d) atualizar(instalados().filter((j) => j.atualizar));
  else if (d.remover) confirmar(d.remover);
  else if (d.tirar) { const j = jogo(d.tirar); j.instalado = false; j.atualizar = false; if (est.destaque === j.id) est.destaque = instalados()[0]?.id; fechar(true); pintar(); aviso(`${j.titulo} desinstalado`, "trash"); }
  else if (d.git) aviso(`No app, abre ${d.git} no GitHub`, "github-logo");
  else if (d.app || "busca" in d) aviso("Esta tela ainda não foi desenhada", "info");
  else if (d.chave) { if (d.chave === "capas") raiz.dataset.capas = raiz.dataset.capas === "sim" ? "nao" : "sim"; else est.ajustes[d.chave] = !est.ajustes[d.chave]; pintar({ manter: true }); lab(); }
  else if (d.seg === "nota") { est.nota[gaveta.id] = d.v; const f = d.foco; const o = origem; opcoes(gaveta.id); origem = o; focar($(`[data-foco="${f}"]`), false); }
  else if (d.seg) { raiz.dataset[d.seg] = d.v; pintar({ manter: true }); lab(); }
});
function destacar(id) {
  if (est.destaque === id) return;
  est.destaque = id; $("#continuar").innerHTML = painel(jogo(id));
  tela.querySelectorAll(".peca").forEach((p) => p.classList.toggle("escolhida", p.dataset.peca === id));
}
const secaoVizinha = (n) => { if ($(".veu")) return; const i = SECOES.findIndex(([s]) => s === est.secao); ir(SECOES[(i + n + SECOES.length) % SECOES.length][0]); };
const alvo = (el) => el?.dataset.opcoes ?? el?.dataset.menu ?? est.jogo ?? (est.secao === "inicio" ? est.destaque : null);
iniciarFoco({
  focou: (el) => { if (el.dataset.peca && raiz.dataset.entrada === "controle") destacar(el.dataset.peca); },
  b: voltar, l: () => secaoVizinha(-1), r: () => secaoVizinha(1),
  x: () => $("[data-busca]")?.click(),
  y: (el) => { const id = alvo(el); if (id && !est.jogo && !$(".veu")) abrir(id); },
  menu: (el) => { if ($(".veu")) return fechar(); const id = alvo(el); if (id) opcoes(id); },
});

/* ============================================================ bancada (fora do aparelho) */
const aparelho = matchMedia("(pointer: coarse)").matches; /* aberto no próprio portátil: sem moldura */
let empe = aparelho ? innerHeight > innerWidth : location.hash === "#em-pe";
function lab() {
  const g = (k, at, ops) => `<div>${ops.map(([v, n]) => `<button data-k="${k}" data-v="${v}" aria-pressed="${v === at}">${n}</button>`).join("")}</div>`;
  $("#lab").innerHTML = g("posicao", empe ? "empe" : "deitado", [["deitado", "Deitado"], ["empe", "Em pé"]]) + g("entrada", raiz.dataset.entrada, [["controle", "Controle"], ["toque", "Toque"]]) + g("capas", raiz.dataset.capas, [["sim", "Com capas"], ["nao", "Sem capas"]]) + g("tema", raiz.dataset.tema, [["escuro", "Escuro"], ["claro", "Claro"]]);
}
$("#lab").addEventListener("click", (e) => { const b = e.target.closest("button"); if (!b) return; const { k, v } = b.dataset; if (k === "posicao") { empe = v === "empe"; medir(); } else raiz.dataset[k] = v; pintar({ manter: true }); lab(); });
new MutationObserver(lab).observe(raiz, { attributes: true, attributeFilter: ["data-entrada"] });
function medir() {
  if (aparelho) empe = innerHeight > innerWidth;
  const [w, h] = empe ? [412, 880] : [960, 540]; tela.classList.toggle("empe", empe); raiz.classList.toggle("cheio", aparelho);
  if (aparelho) return;
  const k = Math.min(1.5, (innerWidth - 48) / w, (innerHeight - 92) / h);
  tela.style.cssText = `width:${w}px;height:${h}px;transform:scale(${k})`; $("#palco").style.cssText = `width:${w * k}px;height:${h * k}px`;
}
addEventListener("resize", medir); medir(); lab(); pintar();
