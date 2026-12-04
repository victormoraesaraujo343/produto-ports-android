# Status

*Atualizado em 2026-12-03.*

## Onde estamos

**v2.0.0 pronta na branch `v2`**, instalada no Odin 2 como "Ports 2" (`app.ports.launcher.v2`), ao lado da 0.2.0. Nada foi publicado: nem a branch, nem o robô novo do `ports-catalogue` (branch local `android-json`).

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
| Última versão instalada (anos dos jogos, volta do jogo sem tela preta) | `PENDENTE` no aparelho: o Odin estava bloqueado |
| Analógico direito girando a peça | `PENDENTE`: só testado com o dedo |
| Abrir um jogo direto no Peanuts Native | `PENDENTE`: o Odin tem 8 GB e ele pede 12 |

## Esperando o Victor

- Testar no Odin com as mãos e ligar "Permitir desta fonte" na primeira instalação.
- Publicar ou não: enviar as duas branches pro GitHub. Sem o robô publicado, o app usa a lista embutida de 2026-12-03 pra requisitos, capas e anos.
- Assinatura definitiva antes de publicar (hoje é a chave de debug deste PC).
- Conferir D-005, D-013 e D-015.

## Próximo

- Títulos com o nome do projeto no lugar do jogo ("ZeldaWWHDRecompAndroid", "Ico-PC"): corrigir em `cover-overrides.json`.
- 216 ports ainda sem capa.
- Issue #6 (desktop).
