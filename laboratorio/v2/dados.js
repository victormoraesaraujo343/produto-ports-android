/* Dados de exemplo. Nomes, consoles, estrelas e datas vêm do ports-catalogue de 03/12/2026;
   instalados, tempo de jogo, tamanhos e vereditos são ilustrativos. */
const L = (s, t) => `https://raw.githubusercontent.com/libretro-thumbnails/${s}/master/Named_Boxarts/${encodeURIComponent(t).replace(/'/g, "%27")}.png`;
const S = (id) => `https://cdn.cloudflare.steamstatic.com/steam/apps/${id}/library_600x900.jpg`;
const N = "Nintendo_-_Nintendo_64";
/* forma: cartucho | cartao | disco · tom: cor da etiqueta quando não há capa */
export const JOGOS = [
  { id: "oot", titulo: "Ocarina of Time", console: "Nintendo 64", forma: "cartucho", tom: 85, capa: L(N, "Legend of Zelda, The - Ocarina of Time (USA)"), v: "vale", instalado: true, tempo: "12 h jogadas", quando: "Ontem", tam: 286, atualizar: true,
    recomps: [{ nome: "Ship of Harkinian", estado: "Jogável", quando: "Há 1 mês", estrelas: 143, mb: 118 }] },
  { id: "dc", titulo: "Dead Cells", console: "Switch", forma: "cartao", tom: 15, capa: S(588650), v: "vale", instalado: true, tempo: "5 h jogadas", quando: "Sábado", tam: 1930,
    recomps: [{ nome: "Peanuts Native", estado: "Na lista do app", quando: "Hoje", estrelas: 2106, mb: 34, varios: 153 }] },
  { id: "sm64", titulo: "Super Mario 64", console: "Nintendo 64", forma: "cartucho", tom: 255, capa: L(N, "Super Mario 64 (USA)"), v: "vale", instalado: true, tempo: "3 h jogadas", quando: "Semana passada", tam: 94, atualizar: true,
    recomps: [{ nome: "SM64CoopDX", estado: "Jogável", quando: "Há 2 meses", estrelas: 334, mb: 71 }] },
  { id: "ac", titulo: "Animal Crossing", console: "GameCube", forma: "disco", tom: 150, capa: L("Nintendo_-_GameCube", "Animal Crossing (USA)"), v: "vale", instalado: true, tempo: "8 h jogadas", quando: "Há 2 semanas", tam: 1460, atualizar: true,
    recomps: [{ nome: "Nookery", estado: "Jogável", quando: "Há 25 dias", estrelas: 1619, mb: 62, ia: true }, { nome: "ACGC Android Port", estado: "Jogável", quando: "Há 2 meses", estrelas: 60, mb: 58, ia: true }] },
  { id: "sh", titulo: "Silent Hill", console: "PlayStation", forma: "disco", tom: 220, capa: L("Sony_-_PlayStation", "Silent Hill (USA)"), v: "ress", instalado: true, falta: true, tempo: "Ainda não jogou", quando: "Instalado hoje", tam: 48,
    recomps: [{ nome: "SilentHillNativePCPort", estado: "Em parte", quando: "Ontem", estrelas: 943, mb: 48, ia: true }] },
  { id: "mkw", titulo: "Mario Kart Wii", console: "Wii", forma: "disco", tom: 235, capa: L("Nintendo_-_Wii", "Mario Kart Wii (USA)"), v: "vale",
    recomps: [{ nome: "KartPad", estado: "Jogável", quando: "Hoje", estrelas: 778, mb: 186, ia: true }, { nome: "DriftDroid", estado: "Jogável", quando: "Há 4 dias", estrelas: 187, mb: 193, ia: true }] },
  { id: "cotl", titulo: "Cult of the Lamb", console: "Switch", forma: "cartao", tom: 20, capa: S(1313140), v: "vale", recomps: [{ nome: "Peanuts Native", estado: "Na lista do app", quando: "Hoje", estrelas: 2106, mb: 34, varios: 153 }] },
  { id: "dave", titulo: "Dave the Diver", console: "Switch", forma: "cartao", tom: 230, capa: S(1868140), v: "vale", recomps: [{ nome: "Peanuts Native", estado: "Na lista do app", quando: "Hoje", estrelas: 2106, mb: 34, varios: 153 }] },
  { id: "pd", titulo: "Perfect Dark", console: "Nintendo 64", forma: "cartucho", tom: 330, capa: L(N, "Perfect Dark (USA)"), v: "ress", recomps: [{ nome: "Perfect Dark Port", estado: "Em parte", quando: "Há 3 meses", estrelas: 111, mb: 44 }, { nome: "Perfect Dark PC Port", estado: "Experimental", quando: "Há 1 mês", estrelas: 11, mb: 39 }] },
  { id: "sf", titulo: "Star Fox 64", console: "Nintendo 64", forma: "cartucho", tom: 260, capa: L(N, "Star Fox 64 (USA)"), v: "ress", recomps: [{ nome: "Starship", estado: "Em parte", quando: "Há 4 meses", estrelas: 121, mb: 52 }] },
  { id: "bk", titulo: "Banjo-Kazooie", console: "Nintendo 64", forma: "cartucho", tom: 60, capa: L(N, "Banjo-Kazooie (USA)"), v: "ress", recomps: [{ nome: "Banjo: Recompiled", estado: "Em parte", quando: "Há 5 meses", estrelas: 118, mb: 81 }] },
  { id: "nb", titulo: "Banjo-Kazooie: Nuts & Bolts", console: "Xbox 360", forma: "disco", tom: 130, v: "cedo", recomps: [{ nome: "Renut", estado: "Experimental", quando: "Ontem", estrelas: 9, mb: 140 }] },
];
export const jogo = (id) => JOGOS.find((j) => j.id === id);
export const VEREDITO = {
  vale: { nome: "Vale a pena", icone: "seal-check" },
  ress: { nome: "Com ressalvas", icone: "warning-circle" },
  cedo: { nome: "Ainda é cedo", icone: "hourglass-medium" },
  nao: { nome: "Não roda aqui", icone: "prohibit" },
};
export const FRASE = {
  vale: (r, n) => (n > 1 ? `De ${n} recomps, ${r.nome} é a mais indicada para o seu Odin 2.` : `${r.nome} está pronta para jogar no seu Odin 2.`),
  ress: (r) => `${r.nome} já abre o jogo, mas o projeto avisa que ainda falta coisa.`,
  cedo: (r) => `${r.nome} ainda é experimental. Vale esperar mais um pouco.`,
};
export const VARIOS = [
  { nome: "Peanuts Native", texto: "153 jogos de Switch", v: "nao", nota: "Pede 12 GB de memória, o seu tem 8" },
  { nome: "Banana Native", texto: "Jogos de Switch 2", v: "nao", nota: "Pede 12 GB de memória, o seu tem 8" },
];
