# Status

*Atualizado em 2026-12-06.*

## Onde estamos

**v2.7.0 na `main`** desde 2026-12-06. Instalada no Odin 2 como "Ports 2" (`app.ports.launcher.v2`). Publicada em Releases como `v2.7.0` (variante normal, `app.ports.launcher`); a chave é outra, então quem tem a 0.2.0 desinstala antes.

A 2.5 refaz o Início e o menu para quando o aparelho está em pé (D-029). O Victor aprovou o desenho e a gaveta de desinstalar; as outras telas em pé ficam para o app da junção (D-031).

## O que a v2.7 traz

- **Filtros atrás de um botão** (D-035): o Descobrir fica só com as capas. "Filtros" ou o Select do controle abrem a gaveta. É o mesmo jeito do Catálogo da Lista.
- **Apps de vários jogos** (D-036): os jogos do Peanuts Native, do Swap2-Native e do Banana Native viram peças com capa, agrupadas pelo selo.

## O que a v2.6 traz (as três pendências antes da junção, D-031)

- **Primeiro uso** (#7, D-032): três passos curtos na primeira abertura.
- **Pasta Ports** (#7, D-034): o app cria a pasta de cada jogo, mostra onde fica e apaga junto ao desinstalar, se o jogador quiser.
- **Animações** (#14), achadas filmando o Odin quadro a quadro: o nome virava logo com um vão no meio; trocar de seção escurecia a tela; a arte do Início demorava na volta; capas e galeria pulavam na tela. Os quatro foram corrigidos e filmados de novo.
- **Modo leve** (#15, D-033): liga sozinho em aparelho simples.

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

Na 2.6, alternando com a 2.5.1 no Odin: mesma prateleira (cerca de 0,8% de quadros atrasados nas duas) e mesma página. Descobrir variou de uma rodada para outra nas duas versões (p90 de 17 a 31 ms), sem diferença entre elas.

Falta medir num celular simples.

## Evidência

| O quê | Selo |
|---|---|
| Selos, página do jogo, gaveta de desinstalar (sem confirmar), lista de recomps, 30 jogos seguidos sem galeria vazia | testado no Odin 2, com controle |
| Desinstalar de verdade: recusa pasta errada, dizer não mantém tudo, dizer sim apaga só a pasta certa | testado em emulador (Android 15), com arquivos de teste |
| Notas antigas viram as novas | testado em emulador e em testes automáticos |
| Trocar capa, voltar pra Lista de jogos, chave do SteamGridDB cifrada | testado no Odin 2 (2.3) |
| Encaixe ao jogar, em pé, capas simples, 4000 eventos aleatórios | testado em emulador |
| Entrar no SteamGridDB pelo site, até a chave | testado no Odin 2 pelo Victor, com a conta dele |
| Início em pé: nove, um e nenhum jogo, texto grande, girar, controle, tema claro, capas simples, jogar com um toque | testado em emulador, em 1080×2400 e 1080×1920 |
| Orientação: abrir, girar (também com gaveta aberta), trocar com o app aberto, reabrir preso | testado em emulador; trocar com o app aberto, também no Odin 2 |
| Início com o Odin em pé | testado no Odin 2, pela opção Em pé |
| IGDB ao vivo | fica para o app da junção (D-031) |
| Desinstalar no Odin | testado no Odin 2 pelo Victor, com um jogo dele |
| Primeiro uso: deitado, em pé, permissão dada e negada, não volta depois de visto | testado em emulador; no Odin, os dois passos com controle |
| Pasta Ports: criar pelo seletor, pasta do jogo criada, desinstalar recomp e pasta juntas; pasta fixa continua igual | testado em emulador, com arquivos de teste |
| Animações corrigidas | filmado no Odin 2 antes e depois |
| Modo leve | medido em emulador sem placa de vídeo (2 núcleos); `PENDENTE` num celular simples |
| Abrir um jogo direto no Peanuts Native | `PENDENTE`: o Odin tem 8 GB e ele pede 12 |

## Esperando o Victor

- Testar a pasta Ports no Odin com um jogo que queira (D-034).
- Ver as boas-vindas (Ajustes › Sobre).
- Um celular simples para medir o modo leve, se houver um à mão.
- Assinatura definitiva antes de publicar um APK (hoje é a chave de debug deste PC).

Issues fechadas em 2026-12-05: #3, #4, #5, #9, #10, #11, #12. Abertas: #7, #14 e #15 (feitas na 2.6, esperando o Victor ver) e #2, #6, #13 e #16 (junção).

## Próximo

- Juntar Ports e Lista de jogos (D-031).
