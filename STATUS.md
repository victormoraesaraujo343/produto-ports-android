# Status

*Atualizado em 2026-12-04.*

## Onde estamos

**v2.0.0 na `main`**, instalada no Odin 2 como "Ports 2" (`app.ports.launcher.v2`), ao lado da 0.2.0. O robô novo também está na `main` do `ports-catalogue`. Ainda não há APK publicado em Releases.

**2.1.0 (2026-12-04):** sons de interface (D-018), montada e testada em emulador. Ainda não usada no celular nem no Odin.

## O que a v2 faz

- 549 jogos na lista, com veredito pro aparelho; 3 apps de vários jogos (172 jogos).
- Instalar, atualizar, trocar, abrir, dar nota e desinstalar, com download que continua atrás de um jogo.
- Interface de console deitada e versão própria em pé, controle e toque, temas escuro e claro (D-016).
- Peças 3D do Blender e encaixe ao jogar.
- Jogo é nome e ano: 289 dos 439 ports têm ano, e nenhum ficou ambíguo. 208 capas conferidas a olho.

## Evidência

| O quê | Selo |
|---|---|
| Navegação por controle, rolagem, encaixe com cartucho e CD, abrir e voltar | `TESTADO NO APARELHO` (por comandos, sem mão humana) |
| Instalar, atualizar, cancelar, desinstalar, em segundo plano, sem rede, girar, processo morto | testado em emulador (Android 15) |
| 24 mil eventos aleatórios sem travar | emulador |
| Sons: qual toca em cada ação, trocar de conjunto, desligar, erro sem rede | testado em emulador (por registro, sem ouvir) |
| Sons: como soam no aparelho, e o de instalação pronta | `PENDENTE` |
| Última versão instalada (anos dos jogos, volta do jogo sem tela preta) | `PENDENTE` no aparelho: o Odin estava bloqueado |
| Analógico direito girando a peça | `PENDENTE`: só testado com o dedo |
| Abrir um jogo direto no Peanuts Native | `PENDENTE`: o Odin tem 8 GB e ele pede 12 |

## Esperando o Victor

- Ligar "Permitir desta fonte" na primeira instalação.
- Listar na issue #14 as animações que ficaram estranhas no uso.
- Assinatura definitiva antes de publicar um APK (hoje é a chave de debug deste PC).
- Conferir D-005, D-013 e D-015.

## Próximo

- Desempenho em celulares simples: issue #15. O Victor usou a v2 no Odin, gostou do conjunto e sentiu o app um pouco pesado.
- Capas: console errado (#11), trocar pelo app (#12), IGDB (#13).
- Refino de animações e visual: #14.
- Títulos com o nome do projeto no lugar do jogo ("ZeldaWWHDRecompAndroid", "Ico-PC"): corrigir em `cover-overrides.json`.
- 216 ports ainda sem capa.
- Issue #6 (desktop).
