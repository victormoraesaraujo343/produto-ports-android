/* ÍCONES — Phosphor (MIT), três pesos com função fixa:
   regular = controles · fill = item ativo e veredito · duotone = ilustra uma linha ou um fator.
   Botões do controle: Kenney Input Prompts (CC0), um jogo de desenhos por controle.
   No app Android os mesmos SVG viram VectorDrawable. */
const base = "/node_modules/@phosphor-icons/core/assets";
const arquivos = {
  ...import.meta.glob("/node_modules/@phosphor-icons/core/assets/regular/{house,compass,books,gear-six,magnifying-glass,play,download-simple,arrows-clockwise,trash,github-logo,dots-three,x,check,caret-right,arrow-left,thumbs-up,thumbs-down,hand-palm,swap,clock,info,battery-high}.svg", { query: "?raw", import: "default", eager: true }),
  ...import.meta.glob("/node_modules/@phosphor-icons/core/assets/fill/{house,compass,books,gear-six,play,seal-check,warning-circle,hourglass-medium,prohibit,thumbs-up,thumbs-down,hand-palm}-fill.svg", { query: "?raw", import: "default", eager: true }),
  ...import.meta.glob("/node_modules/@phosphor-icons/core/assets/duotone/{arrows-clockwise,file-arrow-up,hard-drives,game-controller,pulse,cpu,stack,memory,device-mobile,android-logo,wrench}-duotone.svg", { query: "?raw", import: "default", eager: true }),
};
const botoes = import.meta.glob("./botoes/*/*.svg", { query: "?raw", import: "default", eager: true });

export function icone(nome, peso = "regular", tam = 24) {
  const svg = arquivos[`${base}/${peso}/${nome}${peso === "regular" ? "" : `-${peso}`}.svg`];
  if (!svg) throw new Error(`ícone que não existe: ${nome} (${peso})`);
  return svg.replace("<svg", `<svg class="ic" width="${tam}" height="${tam}" aria-hidden="true"`);
}
/* Desenha os três controles; o CSS mostra o que está em uso. */
export function botao(nome, tam = 26) {
  const largo = nome === "l" || nome === "r";
  return `<span class="bt" aria-hidden="true">${["xbox", "playstation", "nintendo"].map((c) =>
    botoes[`./botoes/${c}/${nome}.svg`].replace(/<svg width="64" height="64"/, `<svg class="bt-${c}" width="${tam}" height="${tam}" viewBox="${largo ? "6 6 52 52" : "7 7 50 50"}"`).replace(/#FFFFFF/gi, "currentColor")).join("")}</span>`;
}
