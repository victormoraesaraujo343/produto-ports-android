# Status

*Atualizado em 2026-12-04.*

## Onde estamos

**v2.5.1 na branch `v2.6`** (em cima da `v2.5`), instalada no Odin 2. A 2.5 refaz o Início e o menu para quando o aparelho está em pé (D-029), para o Victor avaliar, e a 2.5.1 acrescenta a opção Orientação (D-030). O app aparece como "Ports 2" (`app.ports.launcher.v2`). O robô está na branch `capas-certas` do `ports-catalogue`. Nada disso foi enviado ao GitHub, e não há APK publicado em Releases.

## O que a v2.4 traz

- **Selos** no lugar de "Vale a pena", sempre com quem falou (D-027).
- **Desinstalar** com escolha do que sai, incluindo os arquivos do jogo em 30 ports que declaram a pasta (D-028, #10).
- **Prateleira** mais fluida que na 2.2 e na 2.3.
- **Memória:** a página fechada não fica mais guardada, e as imagens se soltam quando o launcher sai da tela.
- GitHub de cada recomp de volta à lista (#9); imagem que não existe mais sai da galeria.

## Desempenho no Odin 2 (#15)

Prateleira, trabalho por quadro em milissegundos, alternando as versões na mesma sessão:

| | 2.2.0 | 2.4.0 |
|---|---|---|
| p90 | 11,7 e 11,8 | 11,4 e 11,4 |
| p99 | 19,2 e 19,3 | 12,8 e 12,8 |
| Quadros que não cabem em 16,7 ms | 2,5% | 0,2% e 0,3% |

O peso da 2.3 era a passagem de uma arte de fundo para outra: o efeito pronto do Compose pintava duas telas inteiras à parte. Na medida do Android, o p90 foi de 15 (2.2), 23 (2.3) e 16 (2.4), com 5,8%, 0,3% e 0,1% de quadros atrasados.

Memória, 30 páginas de jogo seguidas: 381 MB na 2.3 e 323 na 2.4; depois de rolar Descobrir, 402 e 192; em segundo plano, 350 e 164.

Falta medir num celular simples.

## Evidência

| O quê | Selo |
|---|---|
| Selos, página do jogo, gaveta de desinstalar (sem confirmar), lista de recomps, 30 jogos seguidos sem galeria vazia | testado no Odin 2, com controle |
| Desinstalar de verdade: recusa pasta errada, dizer não mantém tudo, dizer sim apaga só a pasta certa | testado em emulador (Android 15), com arquivos de teste |
| Notas antigas viram as novas | testado em emulador e em testes automáticos |
| Trocar capa, voltar pra Lista de jogos, chave do SteamGridDB cifrada | testado no Odin 2 (2.3) |
| Encaixe ao jogar, em pé, capas simples, 4000 eventos aleatórios | testado em emulador |
| Entrar no SteamGridDB pelo site | a página abre; o login até a chave está `PENDENTE` (conta do Victor) |
| Início em pé: nove, um e nenhum jogo, texto grande, girar, controle, tema claro, capas simples, jogar com um toque | testado em emulador, em 1080×2400 e 1080×1920 |
| Orientação: abrir, girar (também com gaveta aberta), trocar com o app aberto, reabrir preso | testado em emulador; trocar com o app aberto, também no Odin 2 |
| Início com o Odin em pé | testado no Odin 2, pela opção Em pé |
| IGDB ao vivo | `PENDENTE`: precisa da chave do Victor |
| Desinstalar no Odin | `PENDENTE`: só com um jogo que o Victor queira tirar |
| Abrir um jogo direto no Peanuts Native | `PENDENTE`: o Odin tem 8 GB e ele pede 12 |

## Esperando o Victor

- Ver como o app fica com o aparelho em pé e dizer se as outras telas seguem esse caminho (D-029).
- Dizer se os selos e a gaveta de desinstalar são o caminho, e conferir as escolhas da D-027.
- Decidir quais issues fechar.
- Autorizar o envio do app e do robô. Sem o robô na `main`, a lista publicada de manhã traz de volta as capas e galerias antigas e não tem as pastas dos jogos.
- Assinatura definitiva antes de publicar um APK (hoje é a chave de debug deste PC).

## Próximo

- Primeiro uso e "arquivo do jogo" (o que falta da #7).
- Versão para PC (#6): o Victor quer em Rust, e fica para depois.
- Juntar Ports e Lista de jogos, depois das pendências dos dois.
