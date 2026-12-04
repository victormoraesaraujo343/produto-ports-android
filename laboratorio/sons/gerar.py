#!/usr/bin/env python3
"""Gera os sons de interface em estudo: três direções, nove momentos.

Tudo é sintetizado aqui, do zero. O Cristal e o Enlace foram feitos depois de medir sons do
menu do PSP e do Sword Art Online (altura, duração, ataque, cauda); nenhum áudio deles é usado
nem copiado: as notas e as frases são outras.
Uso: python3 laboratorio/sons/gerar.py <pasta de saída>   (precisa de numpy)
"""
import sys, wave
from pathlib import Path
import numpy as np

SR = 48000
rng = np.random.default_rng(7)
TAU = 2 * np.pi

# tempos do Encaixe.kt: gira até 1.04, respira até 1.22, encaixa em 1.45, o jogo abre em 1.80
GIRA, RESPIRA, ENCAIXA = 1.04, 1.22, 1.45


def tempo(d): return np.arange(int(d * SR)) / SR
def cai(t, d, ataque=.0015): return np.minimum(t / ataque, 1) * np.exp(-t / d)
def rampa(t, a, b): return np.clip((t - a) / (b - a), 0, 1)
def suave(x): return x * x * (3 - 2 * x)


def soma(d, *partes):
    """Junta (início em segundos, sinal, volume) numa faixa de duração d."""
    s = np.zeros(int(d * SR))
    for ini, x, v in partes:
        i = int(ini * SR); n = min(len(x), len(s) - i)
        if n > 0: s[i:i + n] += x[:n] * v
    return s


def modos(d, lista, ataque=.0008):
    """Corpo que vibra: lista de (frequência, volume, queda)."""
    t = tempo(d)
    return sum(v * np.sin(TAU * f * t) * cai(t, q, ataque) for f, v, q in lista)


def faixa(x, centro, oitavas):
    """Filtra em volta de uma frequência, com largura em oitavas."""
    f = np.fft.rfftfreq(len(x), 1 / SR); f[0] = 1e-3
    return np.fft.irfft(np.fft.rfft(x) * np.exp(-.5 * (np.log2(f / centro) / (oitavas / 2)) ** 2), len(x))


def grave(x, corte, ordem=4):
    f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(np.fft.rfft(x) / np.sqrt(1 + (f / corte) ** (2 * ordem)), len(x))


def ruido(d, centro, oitavas, queda=None, ataque=.0008):
    x = faixa(rng.standard_normal(int(d * SR)), centro, oitavas)
    x /= np.abs(x).max()
    return x if queda is None else x * cai(tempo(d), queda, ataque)


def desliza(d, f0, f1, tau, queda, ataque=.002):
    """Senoide que escorrega de f0 até f1."""
    t = tempo(d); f = f1 + (f0 - f1) * np.exp(-t / tau)
    return np.sin(TAU * np.cumsum(f) / SR) * cai(t, queda, ataque)


def fm(f, d, q, indice=1.4, razao=2.):
    t = tempo(d)
    return np.sin(TAU * f * t + indice * np.exp(-t / (q * .35)) * np.sin(TAU * f * razao * t)) * cai(t, q, .004)


def sala(x, dura, molhado, corte=5000, antes=.006):
    """Ambiente curto em estéreo, com cauda que escurece."""
    x = np.atleast_2d(x); x = np.repeat(x, 2, 0) if len(x) == 1 else x
    n = int(dura * 3 * SR); t = np.arange(n) / SR; m = x.shape[1] + n + int(antes * SR); fora = np.zeros((2, m))
    for c in range(2):
        h = grave(rng.standard_normal(n), corte, 1) * np.exp(-t / (dura / 2.2)); h /= np.sqrt((h ** 2).sum())
        y = np.fft.irfft(np.fft.rfft(x[c], 2 * m) * np.fft.rfft(h, 2 * m), 2 * m)
        fora[c, :x.shape[1]] += x[c]
        a = int(antes * SR); fora[c, a:] += molhado * y[:m - a]
    return fora


def fecha(x, pico_db, dura=None):
    """Tira o grave que o alto-falante não toca, corta, some no fim e acerta o volume."""
    x = np.atleast_2d(x); x = np.repeat(x, 2, 0) if len(x) == 1 else x
    if dura: x = x[:, :int(dura * SR)]
    n = x.shape[1]; f = np.fft.rfftfreq(2 * n, 1 / SR); f[0] = 1e-3
    x = np.fft.irfft(np.fft.rfft(x, 2 * n) / np.sqrt(1 + (70 / f) ** 4), 2 * n)[:, :n].copy()
    k = min(int(.25 * n), int(.12 * SR)); x[:, -k:] *= np.cos(np.linspace(0, np.pi / 2, k)) ** 2
    x = np.tanh(x / np.abs(x).max() * 1.1)
    return x / np.abs(x).max() * 10 ** (pico_db / 20)


def forca(x):
    """Volume percebido, aproximado: energia acima de 300 Hz nos 100 ms mais fortes."""
    m = x.mean(0); f = np.fft.rfftfreq(len(m), 1 / SR); y = np.fft.irfft(np.fft.rfft(m) * (f > 300), len(m)) ** 2
    n = int(.1 * SR); y = np.pad(y, (0, n)); c = np.cumsum(y); return 10 * np.log10((c[n:] - c[:-n]).max() / n + 1e-12)


def ouvido(x):
    """Como a forca, mas pesando as frequências como o ouvido (curva A): som agudo parece mais alto."""
    m = x.mean(0); f2 = np.fft.rfftfreq(len(m), 1 / SR) ** 2
    a = 1.259 * 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2))
    y = np.fft.irfft(np.fft.rfft(m) * a, len(m)) ** 2; n = int(.1 * SR); y = np.pad(y, (0, n)); c = np.cumsum(y)
    return 10 * np.log10((c[n:] - c[:-n]).max() / n + 1e-12)


# volume de cada momento. O Onda manda; os outros acompanham pelo ouvido, um pouco abaixo por serem agudos
ALVO = {'mover': -28.7, 'secao': -23.1, 'confirmar': -21.8, 'voltar': -23.0, 'limite': -26.9, 'abrir': -25.8, 'encaixe': -22.1, 'pronto': -18.4, 'erro': -22.8}
MENOS = {"cristal": 1, "enlace": 2}
GERAL = 6  # dB a mais em tudo, pra não sumir no alto-falante do aparelho


def iguala(conjuntos):
    ganho = lambda x, db: x * min(10 ** (db / 20), .8 / np.abs(x).max())
    for som, alvo in ALVO.items():
        o = conjuntos["onda"]; o[som] = ganho(o[som], alvo + GERAL - forca(o[som]))
        for n, menos in MENOS.items(): conjuntos[n][som] = ganho(conjuntos[n][som], ouvido(o[som]) - menos - ouvido(conjuntos[n][som]))


def nota(n): return 440 * 2 ** ((n - 69) / 12)


# ---------------------------------------------------------------- onda
# redondo e macio: notas que escorregam, sem estalo
def onda():
    r = {}
    r["mover"] = fecha(sala(desliza(.11, 760, 590, .010, .020), .08, .16, 3000), -13, .14)
    r["secao"] = fecha(sala(soma(.3, (0, desliza(.2, 440, 590, .03, .05, .006), 1), (.06, desliza(.2, 590, 880, .03, .05, .006), .6)), .2, .3, 3000), -12, .36)
    r["confirmar"] = fecha(sala(soma(.55, (0, desliza(.5, 440, 660, .022, .10, .003), 1), (.03, fm(880, .45, .12, .8), .35)), .32, .32, 3500), -10, .6)
    r["voltar"] = fecha(sala(desliza(.3, 660, 392, .03, .055, .003), .2, .24, 3000), -12, .34)
    r["limite"] = fecha(desliza(.13, 400, 300, .02, .024), -14, .13)
    d = 3.2; t = tempo(d); mar = ruido(d, 900, 2.4) * np.sin(np.pi * rampa(t, 0, 2.6)) ** 2 * .22; s = np.zeros((2, len(t)))
    for i, (n, v) in enumerate(((53, .9), (60, .7), (67, .55), (69, .5), (76, .34))):
        a = suave(rampa(t, i * .13, i * .13 + .8)) * (1 - suave(rampa(t, 1.5, 3.1)))
        for c, des in enumerate((-.35, .35)):
            f = nota(n) * 2 ** (des * .12 / 12)
            s[c] += v * a * np.sin(TAU * f * t + .7 * np.sin(TAU * .6 * t + i) * np.sin(TAU * f * t))
    r["abrir"] = fecha(sala(s + mar + soma(d, (1.15, fm(nota(84), 1.6, .5, 1.), .3)), 1.2, .5, 4500), -9, 3.8)
    d = 2.2; t = tempo(d); f = 220 * 2 ** (1.0 * suave(rampa(t, 0, GIRA)) - 1.6 * suave(rampa(t, RESPIRA, ENCAIXA)))
    fase = TAU * np.cumsum(f) / SR; a = suave(rampa(t, 0, .4)) * (1 - rampa(t, ENCAIXA - .03, ENCAIXA))
    s = (np.sin(fase) + .35 * np.sin(1.5 * fase)) * a * .30 + ruido(d, 1200, 2) * suave(rampa(t, .1, GIRA)) * (1 - suave(rampa(t, RESPIRA, ENCAIXA))) * .10
    s = s + soma(d, (ENCAIXA, desliza(.4, 190, 84, .03, .10), 1.1), (ENCAIXA + .03, fm(nota(65), .7, .25), .40), (ENCAIXA + .03, fm(nota(72), .7, .25), .34), (ENCAIXA + .05, fm(nota(81), .7, .22), .2))
    r["encaixe"] = fecha(sala(s, .6, .34, 4000), -8, 2.5)
    r["pronto"] = fecha(sala(soma(1.1, (0, fm(nota(72), .9, .14), .8), (.11, fm(nota(77), .9, .15), .8), (.22, fm(nota(84), .9, .24), .8)), .6, .34, 4500), -10, 1.3)
    r["erro"] = fecha(sala(soma(.5, (0, desliza(.2, 330, 294, .03, .05), 1), (.13, desliza(.3, 277, 220, .04, .08), 1)), .2, .2, 2500), -10, .55)
    return r


# ---------------------------------------------------------------- cristal
# no jeito do PSP: um clique seco de 40 ms pra andar e notas puras, redondas, pra todo o resto
def clique(f=7100, v=1.):
    """Estalo de 1 ms com um pio agudo que some em 25 ms."""
    t = tempo(.045); r = rng.standard_normal(len(t)); r = r - grave(r, 1400, 1)
    return v * (r / np.abs(r).max() * np.minimum(t / .0006, 1) * np.exp(-t / .0011) + (.30 * np.exp(-t / .0028) + .13 * np.exp(-t / .012)) * np.sin(TAU * f * t)) * (1 - suave(rampa(t, .028, .045)))


def pulso(f, sobe=.030, desce=.022, d=.3):
    """Nota pura que incha e some, sem ataque nem harmônico."""
    t = tempo(d); e = np.where(t < sobe, np.sin(np.pi / 2 * np.minimum(t / sobe, 1)) ** 2, np.exp(-np.maximum(t - sobe, 0) / desce))
    return np.sin(TAU * f * t) * e


def pio(f, dura, ataque=.003, solta=.010, cai_=.12):
    """Nota pura reta: entra, segura e para."""
    t = tempo(dura + solta); return np.sin(TAU * f * t) * np.minimum(t / ataque, 1) * np.exp(-t / cai_) * (1 - suave(rampa(t, dura - solta, dura + solta)))


def cristal():
    D6, A6, D7, E7, A7 = (nota(n) for n in (86, 93, 98, 100, 105)); r = {}
    r["mover"] = fecha(clique(), -8)
    r["secao"] = fecha(sala(soma(.2, (0, clique(6650), 1), (.012, pulso(D7, .014, .014, .12), .30)), .25, .05), -8, .3)
    r["confirmar"] = fecha(sala(pulso(D6), .55, .075, 6000, .05), -9, .8)
    r["voltar"] = fecha(sala(pio(A7, .065), .30, .05, 9000, .03), -12, .34)
    r["limite"] = fecha(pulso(nota(74), .008, .010, .08), -14)
    d = 3.; t = tempo(d); s = sum(v * np.sin(TAU * nota(n) * t + i) * np.sin(np.pi * rampa(t, ini, ini + 2.3)) ** 2 for i, (n, ini, v) in enumerate(((62, 0, .30), (69, .10, .26), (74, .22, .22), (81, .34, .12))))
    s = s + soma(d, (.62, pulso(D6, .05, .10, .7), .55), (.86, pulso(A6, .05, .11, .7), .48), (1.10, pulso(E7, .05, .16, .9), .40), (1.34, pio(A7, .09, .02, .04), .07))
    r["abrir"] = fecha(sala(s, 1.3, .30, 7000, .03), -9, 3.6)
    s = soma(2.3, (0, clique(6650), .5), *[(.10 + .155 * i, pulso(nota(n), .035, .05, .35), .15 + .025 * i) for i, n in enumerate((74, 81, 86, 88, 93, 98))],
             (ENCAIXA, clique(6200), 1.2), (ENCAIXA, modos(.3, [(120, 1, .05), (240, .5, .03)], .002), .8), (ENCAIXA, pulso(D6, .022, .05, .5), .75), (ENCAIXA + .11, pio(A7, .065), .20))
    r["encaixe"] = fecha(sala(s, .7, .10, 7000, .03), -7, 2.4)
    r["pronto"] = fecha(sala(soma(.9, (0, pulso(D6), .9), (.11, pulso(A6), .75), (.22, pulso(D7, .025, .06, .5), .65), (.33, pio(A7, .065), .16)), .6, .09, 7000, .04), -9, 1.2)
    r["erro"] = fecha(sala(soma(.5, (0, pulso(nota(70), .018, .025, .2), 1), (.12, pulso(nota(69), .018, .05, .3), 1)), .3, .06, 4000, .03), -10, .55)
    return r


# ---------------------------------------------------------------- enlace
# no jeito do menu de Sword Art Online, primeira temporada: notas únicas, limpas e agudas;
# escolher são dois toques que sobem, o menu é um pi-po-pi e a janela abre numa escadinha
T = 2 ** (1 / 12)


def pi(f, d=.06, q=.014):
    return modos(d, [(f, 1, q), (f * 1.255, .14, q * .8), (f * 1.53, .05, q * .6), (f * 2.25, .035, q * .6)], .0012) * (1 - suave(rampa(tempo(d), d * .8, d)))


def toque(f, d, q, v=1.):
    """Um dos dois toques de escolher: a nota, a oitava de baixo, que dura mais, e um brilho curto."""
    return v * modos(d, [(f, 1, q * .75), (f / 2, .58, q), (f * .296, .48, q * .40), (f * .828, .32, q * .22), (f * 2.5, .24, q * .28), (f * 2, .20, q * .34)], .0018) * (1 - suave(rampa(tempo(d), d * .75, d)))


def escolher(d=.48): return soma(d, (0, toque(2294 * T, .075, .07), .85), (.058, toque(3063 * T, d - .058, .095), 1))


DEGRAUS = [(1080, .62), (2505, .50), (3030, .36), (4125, .20), (4390, .16), (5095, .12), (5080, .10)]


def linha(pontos, d):
    """Uma nota só que passa por (segundo, Hz, volume), sem nunca parar."""
    t = tempo(d); x = [p[0] for p in pontos]
    f = np.exp(np.interp(t, x, np.log([p[1] * T for p in pontos]))); v = np.interp(t, x, [p[2] for p in pontos])
    return np.sin(TAU * np.cumsum(f) / SR) * v


def janela(abre=True, passo=.016):
    """Abrir: a nota despenca, quica e sobe em degraus. Fechar é o contrário, crescendo."""
    p = [(0, 1790, .25), (.008, 1500, .42), (.020, 850, .50), (.026, 470, .80), (.034, 425, .72), (.040, 360, .75), (.051, 358, .60)]; t = .052
    for f, v in DEGRAUS: p += [(t, f * 1.015, v), (t + passo - .001, f * .985, v * .9)]; t += passo
    p += [(t, 4900, .07), (t + .060, 1750, .10), (t + .100, 840, .08), (t + .125, 380, .03), (t + .135, 380, 0)]
    if not abre:
        fim = .052 + passo * len(DEGRAUS); p = [(fim - a, f, v) for a, f, v in reversed(p) if a <= fim]; p = [(max(a, 0), f, v) for a, f, v in p] + [(fim + .012, 1950, 0)]
    return linha(p, p[-1][0] + .004)


def cintila(d, f, n, passo=.082, troca=6):
    """Lâmina fina tocada de novo e de novo; no meio do caminho, sobe um tom."""
    s = np.zeros(int(d * SR))
    for i in range(n):
        g = f * (1.143 if i >= troca else 1) * T * (1 + rng.uniform(-.002, .002)); v = (.75 + .25 * np.sin(i * 2.1)) * (1 if i < n * .6 else .8 ** (i - n * .6))
        x = modos(.5, [(g, 1, .11), (g * 2.375, .75, .045), (g * 4.22, .07, .02), (g * .82, .05, .06)], .006); s = soma(d, (0, s, 1), (i * passo, x, v))
    return s


def poeira(d, ini, dura, n, lo=2600, hi=14000):
    """O corpo se desfazendo: centenas de faíscas puras, que vão ficando mais agudas."""
    s = np.zeros((2, int(d * SR)))
    for _ in range(n):
        u = rng.uniform() ** 1.7 * dura; q = rng.uniform(.004, .020); f = np.exp(rng.uniform(np.log(lo), np.log(hi))) * (1 + .25 * u / dura); g = modos(q * 5, [(min(f, 17000), 1, q)], .001)
        i = int((ini + u) * SR); k = min(len(g), s.shape[1] - i); p = rng.uniform(.1, 1.47)
        if k > 0: s[:, i:i + k] += np.outer([np.cos(p), np.sin(p)], g[:k]) * rng.uniform(.3, 1) * (1 - u / dura) ** .8
    return s / np.abs(s).max()


def enlace():
    r = {}
    r["mover"] = fecha(pi(1865 * T, .045, .010), -12)
    r["secao"] = fecha(sala(soma(.21, (0, pi(1865 * T), 1), (.062, pi(1157 * T, .07, .020), .85), (.124, pi(1865 * T, .08, .016), .95)), .06, .03, 8000), -10, .24)
    r["confirmar"] = fecha(escolher(), -9)
    r["voltar"] = fecha(janela(False), -10)
    r["limite"] = fecha(pi(1157 * T * .75, .05, .011), -14)
    frase = soma(.16, (0, pio(3096 * T, .070, .002, .004, 1.), 1), (.077, pio(5517 * T, .070, .002, .004, 1.), .85))
    r["pronto"] = fecha(soma(1.0, *[(i * .270, frase, .46 ** i) for i in range(4)]), -10)
    d = .42; t = tempo(d); u = (t % .050) / .050; volta = np.exp(-t / .13); rg = lambda a, b: np.sin(TAU * np.cumsum(a * (b / a) ** u) / SR) * np.sin(np.pi * u) ** .6
    r["erro"] = fecha((np.sin(TAU * 1950 * T * t) * (.75 + .25 * np.cos(TAU * 20 * t)) + .45 * rg(2050, 3000) + .30 * rg(4500, 6000) + .22 * np.sin(TAU * 975 * T * t) + .10 * np.sin(TAU * 6490 * T * t)) * volta * np.minimum(t / .004, 1), -10)
    # abrir: o capacete liga, com um ronco e uma nota que sobe sem parar; aí o menu cintila e a janela abre
    d = 3.0; t = tempo(d); liga = suave(rampa(t, 0, .35)) * (1 - suave(rampa(t, .95, 1.25)))
    ronco = grave(rng.standard_normal(len(t)), 420, 1); ronco = ronco / np.abs(ronco).max() * liga
    sobe = np.sin(TAU * np.cumsum(620 * 2 ** (4.1 * rampa(t, 0, 1.15))) / SR) * suave(rampa(t, .05, .5)) * (1 - suave(rampa(t, .95, 1.15)))
    s = ronco * .50 + sobe * .16 + soma(d, (1.02, cintila(1.9, 4130, 14), .30), (1.02, janela(), .70))
    r["abrir"] = fecha(sala(s, .30, .08, 10000), -9, 3.0)
    # encaixe: os degraus da janela no tempo do giro; ao entrar, os dois toques e o corpo vira faísca
    d = 2.35; degraus = soma(d, *[(.12 + .125 * i, pi(f * T, .12, .030), .34 - .022 * i) for i, f in enumerate((1080, 1440, 1865, 2294, 2505, 3063, 4125, 5095))])
    t = tempo(d); desce = np.sin(TAU * np.cumsum(5095 * T * 2 ** (-3.6 * rampa(t, RESPIRA, ENCAIXA))) / SR) * rampa(t, RESPIRA - .04, RESPIRA + .04) * (1 - rampa(t, ENCAIXA - .01, ENCAIXA)) * .16
    s = degraus + desce + soma(d, (0, pi(1865 * T), .5), (.1, cintila(1.1, 4130, 12), .07), (ENCAIXA, modos(.5, [(62, .7, .10), (104, 1, .07), (208, .4, .03)], .002), .9), (ENCAIXA, escolher(.6), .55)) + poeira(d, ENCAIXA + .05, .70, 380) * .50
    r["encaixe"] = fecha(sala(s, .25, .08, 11000), -8, 2.35)
    return r


if __name__ == "__main__":
    saida = Path(sys.argv[1]); saida.mkdir(parents=True, exist_ok=True)
    conjuntos = {"cristal": cristal(), "onda": onda(), "enlace": enlace()}
    iguala(conjuntos)
    for nome, conjunto in conjuntos.items():
        for som, x in conjunto.items():
            assert np.isfinite(x).all(), (nome, som)
            with wave.open(str(saida / f"{nome}-{som}.wav"), "wb") as w:
                w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
                w.writeframes((np.clip(x.T, -1, 1) * 32767).astype("<i2").tobytes())
            m = x.mean(0); e = np.abs(np.fft.rfft(m)) ** 2; f = np.fft.rfftfreq(len(m), 1 / SR)
            q = np.abs(m); ini = np.argmax(q > .1 * q.max()) / SR * 1000
            print(f"{nome:8}{som:10}{len(m) / SR * 1000:6.0f} ms  começa {ini:5.1f} ms  pico em {np.argmax(q) / SR * 1000:6.0f} ms  centro {(e * f).sum() / e.sum():6.0f} Hz  força {forca(x):6.1f} dB  topo {20 * np.log10(np.abs(x).max()):6.1f} dB")
