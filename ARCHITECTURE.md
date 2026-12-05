# Arquitetura

Dois módulos em `android/`: `core` (Kotlin puro, com testes) e `app` (Compose, sem Material e sem biblioteca de rede ou imagem). Não há servidor próprio: o app lê arquivos públicos do GitHub.

## De onde vêm os dados

| Arquivo | Quem gera | O que traz |
|---|---|---|
| `ports-catalogue.json` | robô do `ports-catalogue`, todo dia (o Hydra também lê) | os ports: título, console, repositório, estado |
| `android.json` | o mesmo robô, só pro app | pacote, Android mínimo, processador, release, capa, capturas, ano do jogo e os apps de vários jogos |

O app embarca uma cópia dos dois, mostra na hora o que tem e busca a nova por trás (a cada 6 h). Os requisitos vêm do próprio APK, lido por pedaços.

## `core`: as regras

- `Veredito.kt`: vale a pena ou não, por quê, e a nota do jogador mandando.
- `Jogos.kt`: junta as recomps do mesmo jogo. Jogo é **nome e ano**: mesmo nome em anos diferentes são dois.
- `Atualizacao.kt`: número do APK primeiro; com número parado, só release mais nova que a instalada.
- `Casamento.kt`: se um nome é o jogo procurado; com ano, na dúvida não escolhe.
- `Forma.kt`, `Busca.kt`, `Quando.kt`, `Lancamento.kt`, `Prontidao.kt`.

## `app`: dados

- `Repositorio`: porta única da interface. O `id` é da recomp; a `unidade` é do APK (só diferem nos apps de vários jogos, em que muitas recomps dividem um APK).
- `Instalador` + `ReceptorInstalacao`: `PackageInstaller`. Tudo que a resposta precisa vai no próprio intent, porque o processo pode morrer enquanto o Android pergunta. Pergunta que chega com o app fora da tela espera a volta.
- `ServicoDownload`: mantém o download vivo com um jogo na frente.
- `Capas` (SteamGridDB) e `Igdb`: capas e artes com a chave da pessoa. `OrdemDaCapa` e `Galeria`, em `core`, decidem o que aparece. `Imagens` guarda à parte a capa escolhida e põe as grandes direto na GPU. `Pastas` alcança a pasta que o jogador confirmou. `Cofre` cifra as chaves; `EntrarActivity` é o site do SteamGridDB.
- `Pacotes`: o que está instalado e quem é o dono de cada nome de pacote (forks usam o mesmo do original).

## `app`: interface

- `Foco.kt`: tudo que se aperta usa `apertavel`. Cada tela e gaveta é uma `Camada` que lembra o último item; se ele some, o foco vai pra `reserva` ou pro inicial.
- `Moldura.kt` escolhe a composição: em pé (`InicioEmPe`...) ou deitado (`Deitado.kt`). As medidas deitadas são pra 500 de altura e escalam.
- `Anel.kt`: o anel do foco, um por tela ou gaveta; desliza entre os itens.
- `Prateleira.kt`: o Início deitado, desenhado a partir de uma posição só.
- `Desinstalar.kt`: o que sai do aparelho. `TelaCapas.kt`: trocar a capa. `CapaPlana.kt`: capas simples e a abertura delas.
- `Pecas.kt`: superfícies (`relevo`, `cavado`), botões, linhas e etiquetas, com os nomes da Lista de jogos. `Materia.kt`: a luz, a arte do fundo e a prateleira.
- `Objeto.kt` é a peça parada (imagem do Blender); `Palco3D.kt` desenha as malhas em OpenGL ES 2 só enquanto algo se move; `Encaixe.kt` é a animação de jogar.

## Riscos

- **Verificação de desenvolvedor do Google** pode mudar a instalação de APK de fora da loja. Conferir o estado atual antes de publicar.
- **O launcher não enxerga dentro do port**: se falta o arquivo do jogo, é o port que pede.
- **Chave de assinatura:** hoje é a de debug, que muda de PC pra PC. Antes de publicar, criar uma fixa.
