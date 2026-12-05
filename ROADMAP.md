# Roadmap

1. **Lab · deitado** — todas as telas na versão com controle. ✓
2. **Lab · em pé** — as mesmas telas na versão de toque. ✓
3. **Rodada única de refinamento** com o Victor no painel. ✓ (R1: 7 aprovações, sem pedidos)
4. **Catálogo** — `assets.android` detectado sozinho pelo robô do `ports-catalogue` (sem curadoria). ✓
5. **App · esqueleto** — Kotlin + Compose: Início, Ports e Detalhes com foco por controle (issue #1, com catálogo de exemplo). ✓ testado no Odin 2
6. **App · instalar e abrir** — `PackageInstaller`, atualizações e lançamento. ✓ testado no Odin 2
7. **App · arquivo do jogo** — por ora o próprio port pede o arquivo na primeira vez (testado com Gen2Recomped). Conferência de hash no launcher fica pra quando o catálogo trouxer `requiredFiles`.
8. **Teste no aparelho** — celular com controle e um portátil Android. (Odin 2 em uso desde a issue #1.)

9. **v2** — veredito, biblioteca, apps de vários jogos, interface de console, peças 3D. ✓ em código; falta o uso real no Odin e publicar
   - Issues cobertas: #3, #4, #5, #7, #9, #10 e parte da #2 (sem IGDB).
   - Da #7 ficou fora o arquivo do jogo dentro do launcher (o port pede) e o primeiro uso virou a permissão na hora de instalar.
10. **v2.2** — capas pela versão certa (#11), trocar capa (#12), IGDB (#13 e #2), capas simples, refino de animações (#14), link pra Lista de jogos. ✓ em código
11. **v2.3** — identidade visual da Lista de jogos, página do jogo refeita, chaves cifradas, primeira parte do desempenho (#15). ✓ em código
12. **v2.4** — selos no lugar dos vereditos, desinstalar com escolha do que sai (#10), prateleira mais leve. ✓ em código

## Depois (anotado, sem data)

- **Desktop:** levar os avanços (lista com 673 ports, galeria de gameplay, capas, filtro por console) pra um app próprio no PC, começando pelo Linux (escolha do Victor em 2026-12-04; o Hydra recusou a aba Ports). Issue #6.
- Desempenho em celulares simples (#15).

