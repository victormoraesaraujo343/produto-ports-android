# Decisões

## D-001 — Catálogo de ports, não emulador nem pacote próprio

**Status:** aceita · **Data:** 2026-10-26

**Contexto:** havia dois caminhos possíveis. Um era instalar os APKs oficiais de cada port; o outro, embutir os ports como bibliotecas num app só.

**Decisão:** o app instala e atualiza os APKs oficiais de cada port e abre cada um deles.

**Por quê:** não redistribuímos binário de ninguém, a licença fica com cada projeto e o trabalho é muito menor.

**Consequências:** não existe menu dentro do jogo. A volta pro launcher depende do Android (botão de voltar ou de recentes), e a configuração do arquivo do jogo muda de port pra port.

**Rever quando:** um port importante não tiver APK, ou a verificação de desenvolvedor do Google bloquear a instalação.

## D-002 — Visual do Hydra, comportamento a partir da pesquisa do Roseta

**Status:** aceita · **Data:** 2026-10-26

**Decisão:** o visual vem do Hydra: fundo `#121212`, Noto Sans, botões claros, raio de 8px, capas com sombra e banner grande. A organização e o comportamento vêm da pesquisa do Roseta (`roseta-ux/SYNTHESIS.md` e `roseta-design-system/PRINCIPLES.md`).

**Por quê:** o Victor pediu "a aparência do Hydra", e a pesquisa do Roseta já responde como um launcher pra portátil deve se comportar.

## D-003 — Um app que muda de jeito conforme a posição do celular

**Status:** aceita · **Data:** 2026-10-26

**Decisão:** deitado, o app funciona com controle: seções no topo trocadas com L1/R1, arte do jogo em foco como fundo e fileira de recentes. Em pé, funciona com o dedo: abas embaixo e lista. Nas duas posições, as seções são as mesmas (Início, Ports e Ajustes).

**Por quê:** o Victor escolheu juntar as opções A e C dos mockups (`laboratorio/_mockups/`). Manter as mesmas seções segue o princípio P-24 do Roseta, de que trocar de modo de uso muda a forma de interagir, não a estrutura.

## D-004 — Lab primeiro, mas pouco; depois o app

**Status:** aceita · **Data:** 2026-10-26

**Decisão:** as telas nascem no `laboratorio/` (HTML com o painel de Refinamento) em poucas rodadas. Depois vira app nativo.

**Por quê:** o Victor pediu um ritmo rápido, com pouca coisa no lab e logo partindo pro app.

## D-005 — App nativo em Kotlin + Jetpack Compose

**Status:** proposta (escolha da IA, o Victor ainda não opinou) · **Data:** 2026-10-26

**Por quê:** instalação de APK (`PackageInstaller`), acesso a arquivos (SAF) e entrada de controle são APIs nativas. O `roseta-launcher` já usa Kotlin + Compose, então dá pra reaproveitar padrões de lá.

## D-006 — Painel de Refinamento do portfólio

**Status:** aceita · **Data:** 2026-10-27

**Decisão:** o lab usa o painel do `victor-moraes-site` (layouts A/B/C, aprovar várias variações, arquivo de conversas), não o do `lab-modelo-loja`.

**Por quê:** o Victor pediu, porque considera o outro muito ruim.

**Consequências:** a variação troca com Shift + ←/→, já que as setas são o direcional do app. A página do sistema do painel não veio junto, porque depende da identidade do portfólio. Detalhes em `laboratorio/refinamento/README.md`.

## D-007 — Só o texto essencial

**Status:** aceita · **Data:** 2026-10-27

**Contexto:** no primeiro teste no Odin, o Victor achou o app "com texto de filler em extremo excesso".

**Decisão:** cada informação aparece uma vez e só onde é usada. O estado só aparece quando pede atenção, já que "Pronto" fica implícito no botão "Jogar". Explicação só existe onde o jogador precisa agir (ex.: "Serve: …"). As dicas de botões não repetem o que um botão grande já mostra. Detalhes técnicos (port, tipo, versão, projeto) ficam só na ficha de Detalhes.

**Consequências:** sai o nome sobre a capa em foco, que tinha sido aprovado na R1 (variação `recentesNome = foco`), porque repetia o título grande e o nome na arte. Se o Victor quiser de volta, é só reverter esse ponto. O lab ainda tem os textos antigos e vale como referência de layout, não de texto.

## D-008 — Ver os Detalhes antes de instalar

**Status:** aceita (pedido do Victor) · **Data:** 2026-10-27

**Decisão:** numa capa de port ainda não instalado, A abre os Detalhes, e o "Instalar" fica só lá dentro. Pra port instalado, A continua jogando direto.

**Por quê:** o Victor quer ver do que se trata (descrição, versão, tamanho, projeto) antes de baixar.

## D-009 — Detalhes com galeria de gameplay e fundo animado

**Status:** aceita (escolha do Victor no mockup `laboratorio/_mockups/03-galeria.html`: A + 1 + I2) · **Data:** 2026-10-27

**Decisão:**
- **Fundo (A):** as imagens da galeria vão passando (troca a cada ~6 s, com fade e zoom lento), atrás de um véu escuro.
- **Galeria em cima do nome** (mudança do Victor, que substitui o "1 + I2"): o visor 16:9 e as miniaturas **sem legenda** ficam no topo da coluna da esquerda, com o nome, o estado e os botões embaixo. ←/→ trocam a imagem e A abre em tela cheia.
- **Coluna da direita:** "O que o port precisa", "Sobre" e "Ficha", rolando.
- **Só gameplay, nesta ordem:** imagens do próprio port no repositório (README e pastas de imagens), depois as capturas do jogo original no libretro-thumbnails (todas as versões, sem repetidas) e por último a tela de título. A caixa não entra na galeria; ela já é a capa.

**Por quê:** o fundo dos Detalhes ficava vazio ou com uma imagem aleatória. O Victor pediu uma galeria, e com mais gameplay que capas.

**O que não deu:** clipe em vídeo. Não há fonte aberta de vídeo, e nenhum README verificado tinha vídeo ou GIF. Se um GIF aparecer, ele entra como imagem.

## D-010 — Um jogo por capa, com a fonte escolhida no Instalar

**Status:** aceita (escolha do Victor no mockup `laboratorio/_mockups/04-fontes.html`: B + 2) · **Data:** 2026-10-27 · issue #8

**Decisão:**
- A lista mostra cada **jogo** uma vez. Ports com o mesmo título (sem parênteses, acento e pontuação) viram as **fontes** desse jogo, mesmo vindo de consoles diferentes (Xbox 360 e PC).
- **Capa (B):** com mais de uma fonte, a capa mostra "N fontes" embaixo à esquerda. A capa e o estado são os da fonte instalada; sem nenhuma instalada, os da sugerida.
- **Instalar (2):** com várias fontes, abre uma janela no meio, como o "Baixar" do Hydra: nome, dono, versão, data, estrelas e tamanho de cada uma, com as etiquetas Sugerida, Instalada e Feito com IA. Com uma fonte só, instala direto.
- **Sugerida:** testada ou curada primeiro, depois a com mais estrelas, depois a mais recente.
- **Instalado:** "Jogar" abre a fonte instalada; "Trocar fonte" abre a mesma janela. Ficou "Trocar fonte" e não "Opções ☰", porque o menu de Opções ainda não existe (#7).

**Por quê:** o mesmo jogo aparecia várias vezes (Perfect Dark 3×, Mario Kart Wii 2×), e o Victor pediu que fosse igual ao Hydra.

**Limite:** o agrupamento depende do título do catálogo. Entradas com o nome do repositório no lugar do título (ex.: "ZeldaWWHDRecompAndroid") não se juntam ao jogo.

## D-011 — v2: biblioteca completa de recomps, quase um segundo launcher

**Status:** aceita (pedido do Victor) · **Data:** 2026-12-03 · desenho em `docs/v2/DESENHO.md`

**Decisão:** o app passa a ajudar a decidir (veredito automático, com a nota do jogador mandando), a gerenciar (atualizar, trocar, desinstalar) e a incluir apps que rodam vários jogos. Não substitui a tela inicial do Android.

**Consequência:** D-001 continua valendo; um app de vários jogos é só mais um APK oficial.

## D-012 — Visual próprio, no lugar do visual do Hydra

**Status:** aceita (protótipo `laboratorio/v2`) · **Data:** 2026-12-03 · substitui a parte visual da D-002

**Decisão:** cada jogo é um objeto (cartucho, cartão ou estojo) que funciona sem capa; ícones Phosphor; botões do controle com o desenho de cada controle; temas escuro e claro; menu ao lado do polegar esquerdo. O mockup `_mockups/05-v2-direcoes.html` foi rejeitado.

**Anotado pra depois (Victor):** ainda está "flat demais" e dá pra melhorar. Não mexer agora.

## D-013 — Entram na lista de um jogo só o que dá pra verificar

**Status:** proposta (escolha da IA) · **Data:** 2026-12-03

**Decisão:** requisitos vêm do APK; memória só quando conferida à mão; port sem avaliação aparece como "Sem avaliação". Peanuts Native pede 12 GB, e o Odin 2 do Victor tem 8: aparece com aviso.

## D-014 — Texto só quando ajuda a decidir ou a agir

**Status:** aceita (pedido do Victor, reforça a D-007) · **Data:** 2026-12-03

**Decisão:** nenhuma frase "legalzinha", nenhum subtítulo que repete o título, nenhum dado que é igual pra todos os jogos. Cada informação aparece uma vez. Aviso só pra erro ou pra algo que a tela não mostra. O que o Android já pergunta, o app não pergunta de novo.

**Consequência:** o protótipo `laboratorio/v2` vale como visual, não como texto.

## D-015 — Artes prontas do robô, com o jogo na frente do projeto

**Status:** proposta (escolha da IA) · **Data:** 2026-12-03 · muda a ordem da galeria da D-009

**Contexto:** o site do libretro que listava as artes passou a responder 404, e parte das imagens dos repositórios não é de jogo (ex.: KartPad).

**Decisão:** o robô casa capa e capturas uma vez (libretro e Steam, só nome igual) e o app recebe os endereços. A galeria mostra primeiro as capturas do jogo e depois as do projeto, até 10. Nome igual ao de um remake se corrige em `cover-overrides.json`. A chave do SteamGridDB segue opcional, pro que faltar.

## D-016 — Interface de console, com matéria e peças em 3D

**Status:** aceita (pedido do Victor) · **Data:** 2026-12-03 · completa a D-012 e substitui a moldura deitada do protótipo

**Decisão:**
- **Peças:** cartucho, cartão (Switch, portáteis, PC e o que não se conhece) e CD na capinha (consoles de disco), modeladas por código no Blender (`ferramentas/3d`). Paradas são imagem; em movimento são malha, num renderizador próprio pequeno, sem biblioteca.
- **Jogar:** a peça sai de onde está, gira no centro e encaixa na fenda da borda de baixo; então o jogo abre (1,8 s; dá pra desligar em Ajustes, e some com as animações do Android desligadas).
- **Deitado não é o em pé esticado:** barra em cima com L/R, prateleira no Início, consoles ao lado da grade em Descobrir, lista e ficha na Biblioteca, grupos e opções em Ajustes.
- **Matéria:** uma luz só, de cima à esquerda, em painéis, botões, rebaixos e peças; a luz do ambiente muda com o jogo em foco.
- **Controle e toque:** L2/R2 pulam a lista, o analógico direito (ou o dedo) gira a peça, gavetas fecham arrastando.

## D-017 — Jogo é nome e ano

**Status:** aceita (pedido do Victor) · **Data:** 2026-12-03

**Decisão:** o robô descobre o ano de cada jogo (o que o projeto diz, Wikidata, época do console). Mesmo nome em anos diferentes são jogos separados, o ano aparece ao lado do console, e a capa só entra se o ano bater. Na dúvida, sem capa e com aviso. O que o projeto confirma e a regra não alcança se corrige em `cover-overrides.json`.

## D-018 — Sons de interface, em três conjuntos

**Status:** aceita (pedido do Victor) · **Data:** 2026-12-04

**Decisão:** o app tem som ao andar, trocar de seção, escolher, voltar, chegar no fim da lista, encaixar, abrir, terminar uma instalação e falhar. Em Ajustes › Sons: Sem som, **Cristal** (jeito do PSP), **Onda** (macio) e **Enlace** (jeito do menu de Sword Art Online, primeira temporada).

- Tudo é sintetizado em `laboratorio/sons/gerar.py`. Cristal e Enlace foram feitos medindo sons de referência; nenhum áudio da Sony ou da série entra no app nem no repositório.
- Um aperto toca um som só: o mais importante do que aconteceu (`Som`, em ordem).
- Volume de mídia, e nada toca com o launcher fora da tela.

**Escolha da IA, a conferir:** Cristal vem ligado de fábrica.

## D-019 — A capa é da versão de que o port saiu

**Status:** aceita (pedido do Victor, #11) · **Data:** 2026-12-04 · completa a D-015 e a D-017

**Decisão:** quando o catálogo não diz o console, o robô lê o nome, a descrição e o começo do README do projeto. Port de PC ou de console de mesa nunca mostra caixa de portátil. Sem capa da própria versão, entra a de outro console de mesa, marcada como provisória (`coverFrom`), e o app a troca se o SteamGridDB ou o IGDB tiver outra.

**Atenção antes de distribuir:** seis capas de PC fixadas à mão em `cover-overrides.json` apontam pro LaunchBox, que não tem licença clara pra uso em outros apps. Pedir permissão ou trocar.

## D-020 — Quem manda na capa

**Status:** aceita (pedido do Victor, #12 e #13) · **Data:** 2026-12-04

**Decisão:** a ordem é a escolhida pelo jogador, a do robô, o SteamGridDB, o IGDB e, por último, a provisória do robô. A escolha vale pro jogo inteiro (todas as recomps), fica no aparelho com cópia da imagem e só sai com "Automática". As chaves do SteamGridDB e do IGDB são de cada pessoa e ficam só no aparelho.

## D-021 — Peças 3D ou capas simples

**Status:** aceita (pedido do Victor) · **Data:** 2026-12-04

**Decisão:** em Ajustes › Aparência, os jogos aparecem como peças 3D (padrão) ou como capas simples, no desenho da Lista de jogos. A capa ocupa a mesma caixa da peça, então nenhuma tela muda de medida. Com capas simples não há giro nem encaixe: ao jogar, a capa vem ao centro e a tela apaga em meio segundo.

## D-022 — Um movimento só

**Status:** aceita (pedido do Victor, #14) · **Data:** 2026-12-04

**Decisão:**
- A prateleira do Início sai de um número só (a posição). Lugar, tamanho e luz das peças são conta em cima dele, feita no desenho; o lugar de destaque é fixo e os jogos passam por ele.
- O foco é um anel só por tela, que desliza de um item pro outro.
- O que está atrás de uma gaveta não muda enquanto ela está aberta. Botões não piscam quando o jogo em destaque troca.

## D-023 — Arte do jogo no fundo

**Status:** aceita (pedido do Victor, #2) · **Data:** 2026-12-04

**Decisão:** o Início e a página do jogo têm a arte dele no fundo: a oficial do IGDB, se houver chave; senão, gameplay. Apagada onde há texto. Dá pra desligar em Ajustes.

## D-024 — Outros apps abrem um jogo aqui

**Status:** aceita (pedido do Victor, pela Lista de jogos) · **Data:** 2026-12-04

**Decisão:** `ports://port/<id>` abre a página do jogo com aquela recomp escolhida. Como vem de fora, só navega: não instala nem abre jogo. Id desconhecido fica no Início.

## D-025 — A cara é a da Lista de jogos, com o que é do Ports

**Status:** aceita para teste (pedido do Victor) · **Data:** 2026-12-04 · muda o desenho da D-012 e da D-016

**Decisão:** cores, tipos e superfícies (`relevo`, `cavado`) são os mesmos da Lista de jogos, com os mesmos nomes, pra facilitar a união dos dois apps. Do Ports ficam as peças 3D, o encaixe ao jogar, a prateleira e o anel de foco que desliza.

- A página do jogo rola: arte grande, logo do jogo, botões logo abaixo, galeria grande e cards. O nome técnico da recomp fica no card dela.
- A escolha da recomp é uma gaveta, aberta pelo botão "N recomps".
- Arte e logo vêm do IGDB, do SteamGridDB (com a chave da pessoa) ou da Steam. Gameplay no fundo entra desfocado: placar e botões brigavam com o título.
- Ajustes: Aparência e sons, Capas, Recomps, Sobre.
- Aberto por outro app, voltar devolve a esse app.

## D-026 — Chaves cifradas e fora do backup

**Status:** aceita (pedido do Victor, pelo chat Odin) · **Data:** 2026-12-04 · completa a D-020

**Decisão:** as chaves do SteamGridDB e do IGDB ficam cifradas com o Android Keystore (`Cofre`). A que já estava salva em texto puro é trazida, conferida e só então apagada. O backup do Android leva só ajustes, notas, uso e escolhas. Dá pra conectar o SteamGridDB entrando no site: o app reconhece a chave na página e não vê o que se digita.

## D-027 — Selos: funciona neste aparelho?

**Status:** aceita (pedido do Victor, pelo chat Odin) · **Data:** 2026-12-04 · substitui a D-013 e a D-014 nos nomes

**Decisão:** sai "Vale a pena", que parecia nota do jogo. O selo fala só do funcionamento: **Funciona** (o jogador marcou), **Deve funcionar** (o projeto diz que dá para jogar e o aparelho atende), **Em parte**, **Experimental** e **Não funciona aqui**. Sempre com quem falou: "Segundo o projeto" ou "Você marcou". Sem informação, sem selo. A pergunta ao jogador é "Funcionou aqui?", e as notas antigas continuam valendo.

**Escolhas da IA, a conferir:**
- **Falta de memória** não é selo próprio. O jogável desce para "Em parte" e o motivo aparece ("Pede 12 GB de memória, o seu tem 8"). Não impede instalar.
- **Parado há mais de um ano** deixou de rebaixar: a data não diz que o jogo falha. Ela continua visível na ficha.
- "Não funcionou" marcado pelo jogador não impede abrir nem instalar. Só o que o aparelho não atende impede.

## D-028 — Desinstalar com escolha do que sai

**Status:** aceita (pedido do Victor, #10) · **Data:** 2026-12-04 · aprovada por ele em 2026-12-05, depois de desinstalar um jogo de verdade no Odin

**Decisão:** uma gaveta mostra cada recomp instalada do jogo e os arquivos dele, com caixa e tamanho. A recomp vem marcada; os arquivos, não. O botão diz quanto libera.

- A pasta só aparece quando o projeto a declara no README. São 30 ports, em `game-folders.json` no `ports-catalogue`, escrito à mão. Nunca se adivinha.
- O acesso é pela tela de pastas do Android: o jogador confirma, e o app só alcança aquela pasta. Se ele escolher outra, nada acontece. O app não pede acesso a todos os arquivos.
- As pastas só são apagadas depois que o Android desinstalou tudo o que foi marcado. Dizer não em qualquer pergunta mantém tudo.
- O aviso do progresso diz se ele fica, sai ou se o projeto não conta.

**Limite:** o tamanho da recomp é o do app instalado. O que ela guardou no espaço dela sai junto, mas o Android não conta quanto é.

## D-029 — Com o aparelho em pé, o Início é de celular

**Status:** aceita (aprovada pelo Victor em 2026-12-05, pelo chat Odin) · **Data:** 2026-12-04

**Decisão:** em pé, o alto é o último jogo (peça, logo, arte sem cartão em volta e um botão Jogar largo), e embaixo vêm os outros instalados, três por linha. Um toque na peça joga, com o encaixe saindo dela; segurar abre as opções. Atualizações e busca são dois botões no alto. Com menos de cinco instalados, aparecem sugestões. O menu fica preso na borda de baixo, como na Lista de jogos. Ao girar, o jogo em destaque continua em destaque.

As outras telas em pé (Descobrir, Biblioteca, página do jogo, busca, gavetas) **não** serão redesenhadas neste app: isso fica para o app que nascer da junção com a Lista de jogos.

## D-030 — O app segue a orientação do aparelho

**Status:** aceita (pedido do Victor, pelo chat Odin) · **Data:** 2026-12-04

**Decisão:** o app nunca escolhe como abrir: fica como o aparelho estiver, respeitando a trava de giro dele. Em Ajustes › Aparência e sons › Orientação dá pra prender em Deitado ou Em pé; Automática é o padrão. Trocar vale na hora e não tira o jogador da tela em que está.

## D-031 — O que fica para o app da junção

**Status:** aceita (Victor, 2026-12-05, pelo chat Odin) · **Data:** 2026-12-05

**Decisão:** antes de juntar Ports e Lista de jogos, este app zera só três pendências: refino das animações (#14), app leve em celular simples (#15) e primeiro uso mais arquivo do jogo (#7). Fica para o app da junção:

- as outras telas em pé (D-029);
- o tom da cor principal (#16), escolhido uma vez para os dois;
- IGDB ao vivo, com a chave dele (#2, #13);
- a versão de PC (#6), em Rust.

## D-032 — Primeiro uso e arquivos do jogo

**Status:** aceita (pedido do Victor, #7) · **Data:** 2026-12-05

**Decisão:** na primeira abertura, três passos que ocupam a tela toda: o que o app faz (e que não vem com jogos), a permissão de instalar e, se ainda não houver, a entrada no SteamGridDB. Voltar pula; depois de visto, não aparece mais. Ajustes › Sobre › Ver as boas-vindas mostra de novo.

Os textos são o essencial: título, no máximo uma linha e os botões (pedido do Victor).

Na página do jogo, quando o projeto diz a pasta (29 ports, `game-folders.json`), um card **Arquivos do jogo** mostra onde os arquivos vão. Só aponta: o app não confere nem copia nada. Uma conferência automática dos arquivos chegou a ser feita e saiu: cada projeto organiza os arquivos de um jeito, e o catálogo não diz quais são.

## D-033 — Modo leve

**Status:** aceita (#15) · **Data:** 2026-12-05

**Decisão:** em aparelho com até 4 GB de memória ou até 4 núcleos, o modo leve começa ligado: sem sombras borradas, sem o grão do fundo e com a abertura simples ao jogar. As peças 3D, a arte e as animações de tela continuam. Ajustes › Aparência e sons › Modo leve liga e desliga.

**Limite:** medido só em emulador sem placa de vídeo, em que tudo é muito mais lento que num celular simples. Lá, o modo leve deixou os quadros uns 10% mais curtos. Falta um celular simples de verdade.

## D-034 — A pasta Ports organiza os jogos

**Status:** aceita (ideia do Victor, 2026-12-05) · **Data:** 2026-12-05

**Decisão:** o app organiza os arquivos dos jogos numa pasta **Ports** no armazenamento interno.

- Na página do jogo, "Criar a pasta Ports" abre o seletor do Android, que oferece criar a pasta. O jogador confirma uma vez, e o acesso vale para tudo o que está dentro.
- Ao instalar, cada recomp sem pasta fixa ganha a sua: `Ports/<nome do jogo>`. A página mostra onde fica.
- O app não manda em onde a recomp procura o jogo. A que deixa escolher, o jogador aponta para essa pasta. A de pasta fixa (os 29 de `game-folders.json`) usa a dela, e é essa que o app mostra.
- "Escolher a pasta que a recomp usa" associa outra pasta, para a recomp que o app não conhece.
- A gaveta de desinstalar (D-028) oferece apagar a recomp e a pasta associada juntas. A Ports nunca sai.

## D-035 — Os filtros do Descobrir ficam atrás de um botão

**Status:** aceita (pedido do Victor, 2026-12-06) · **Data:** 2026-12-06

**Decisão:** a coluna de filtros da esquerda sai, e as capas ocupam a largura toda (deitado, 6 por fileira).

- No topo da grade fica o botão "Filtros". Com filtro ligado, ele mostra qual é (ex.: "Deve funcionar · Switch") e ganha um ✕ ao lado, que limpa tudo. À direita fica a contagem.
- O botão, ou o **Select** do controle (View no Xbox, − no Nintendo, Create no PlayStation), abre uma gaveta com dois grupos: "Mostrar" (Todos / Deve funcionar / Vários jogos) e "Console". Escolher já aplica o filtro, e a gaveta fica aberta. B ou Select fecham.
- Em pé, um botão só com o funil fica ao lado da busca, e a fileira de chips sai.
- O jeito foi combinado com a Lista (Catálogo) para valer igual nos dois apps e depois no Camel. O Select foi escolhido porque estava livre nos dois; na Lista, o Y já é "quero jogar".

## D-036 — A lista de um app de vários jogos é uma grade de peças

**Status:** aceita (aprovada pelo Victor, 2026-12-06) · **Data:** 2026-12-06

**Decisão:** em Peanuts Native, Swap2-Native e Banana Native, os jogos aparecem como peças com capa, iguais às do Descobrir, e não em cartões compridos.

- Os jogos ficam agrupados pelo selo: primeiro o que funciona, depois "Em parte", "Experimental" e "Não funciona aqui". Cada grupo mostra quantos jogos tem.
- Embaixo de cada peça vai só o ano, porque o console é o mesmo em todos.
- No topo ficam o nome do app, quantos jogos ele tem, o aviso que vale para todos e o botão de instalar.
- Na barra de baixo aparece o nome inteiro do jogo em foco, com o selo.

## Decisões da IA que o Victor precisa conferir

- **Q-a:** "Ports" substitui Catálogo e Biblioteca, com filtros Instalados, Disponíveis e Atualizações.
- **Q-b:** não existe aba Downloads; o progresso aparece na capa do próprio jogo.
- **Q-d:** em pé, tocar num jogo abre os detalhes; a ação principal fica num botão na própria linha (Início) ou na barra presa embaixo (Detalhes). Segurar o dedo abre as Opções, como atalho.
- **Q-c:** deitado, o direcional pra baixo abre a lista completa de ports, e os detalhes ficam no Y. Isso resolve aqui o conflito C-1 do Roseta.
