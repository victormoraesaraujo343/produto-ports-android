# Status

*Atualizado em 2026-12-04.*

## Onde estamos

**v2.3.0 na branch `v2.3`** (em cima da `v2.2`), instalada no Odin 2 como "Ports 2" (`app.ports.launcher.v2`). O robô está na branch `capas-certas` do `ports-catalogue`. Nada disso foi enviado ao GitHub, e não há APK publicado em Releases.

## O que a v2.3 traz

- A identidade visual da Lista de jogos, com as peças 3D e as animações do Ports (D-025).
- Página do jogo refeita: arte grande, logo, galeria grande e cards.
- Chaves cifradas e fora do backup; entrar no SteamGridDB pelo site (D-026).
- Voltar devolve ao app que abriu a página.
- Trocar capa abre na capa em uso.
- Robô: teclas, ícones e peças de menu saíram das galerias (mais de 80 imagens); caixa de outro console é sempre marcada como provisória (14 ports, entre eles Sonic Unleashed).

## Desempenho no Odin 2 (#15)

Mesmo roteiro nas duas versões, em milissegundos por quadro (p90):

| | 2.2.0 | 2.3.0 |
|---|---|---|
| Página do jogo | 21 e 23 | 15 e 15 |
| Descobrir | 31 e 30 | 19 e 29 |
| Abrir e fechar gaveta | 32 e 32 | 34 e 26 |
| Prateleira | 18 e 18 | 26 e 25 |

A prateleira ficou mais pesada: agora cada jogo traz arte grande e logo. A mediana dela foi de 11 para 12 ou 13, e os quadros atrasados seguem em 3 a 4%. Depois dessas medições o processador passou a trabalhar cerca de 25% menos ao abrir gavetas e andar na grade (amostras do `simpleperf`: 1806 para 1346 e 1826 para 1362), com o som fora da linha de desenho, sem descrever a tela a um serviço que não pode lê-la e sem recalcular títulos.

Falta: medir num celular simples.

## Evidência

| O quê | Selo |
|---|---|
| Página do jogo, Início, Descobrir, Biblioteca, Opções, Ajustes, Trocar capa, voltar pra Lista de jogos | testado no Odin 2, com controle |
| Chave do SteamGridDB já salva continua valendo depois da troca; capas, logos e artes ao vivo | testado no Odin 2 |
| A chave antiga sai do texto puro | testado em emulador, com chave de mentira |
| Encaixe ao jogar, em pé, tema claro, capas simples, 3000 eventos aleatórios | testado em emulador (Android 15) |
| Regras de capa, galeria, artes e leitura do IGDB | testes automáticos |
| Entrar no SteamGridDB pelo site | a página abre; o login até a chave está `PENDENTE` (conta do Victor) |
| IGDB ao vivo | `PENDENTE`: precisa da chave do Victor |
| Analógico direito girando a peça | `PENDENTE`: só testado com o dedo |
| Abrir um jogo direto no Peanuts Native | `PENDENTE`: o Odin tem 8 GB e ele pede 12 |

## Esperando o Victor

- Dizer se a cara nova é o caminho (D-025).
- Autorizar o envio do app e do robô. Sem o robô na `main`, a lista publicada de manhã traz de volta as capas e galerias antigas.
- Assinatura definitiva antes de publicar um APK (hoje é a chave de debug deste PC).
- Conferir D-005, D-013 e D-015.

## Próximo

- Ports pra PC, começando pelo Linux: #6.
- Juntar Ports e Lista de jogos, depois da revisão do Victor.
- 206 ports ainda sem capa.
