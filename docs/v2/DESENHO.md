# Ports v2 · desenho

*2026-12-03. Pedido do Victor; visual aprovado no protótipo `laboratorio/v2` ("no momento tá ótimo, não vamos mexer mais que isso").*

## Intenção

O lugar único pra descobrir quais jogos já rodam nativos no Android, saber qual recomp vale a pena **neste aparelho**, instalar, jogar e cuidar de tudo depois. É quase um segundo launcher, só de recomps e decomps: os ícones não precisam ficar na tela inicial.

**Anti-metas:** veredito que promete o que não foi verificado; tela que só fica bonita com capa; ícone improvisado; botão que o controle não alcança ou o dedo não acerta.

## Caminhos considerados

1. **Evoluir o app atual (escolhido pela IA):** `core` e `dados` já instalam, abrem e atualizam de verdade no Odin. Troca-se a interface inteira e ampliam-se as regras.
2. Começar outro app: perderia o que já foi testado no aparelho.
3. Embrulhar o protótipo HTML: foco, desempenho e instalação ficariam piores que nativos.

## Modelo

- **Jogo** é o que se vê. **Recomp** é uma forma de rodá-lo (o `Port` de hoje).
- **App de vários jogos** (Peanuts Native, Swap2-Native, Banana Native): cada jogo da lista dele vira uma recomp do jogo correspondente, com `appMulti`. Instalar instala o app uma vez; abrir usa o contrato público do app (`title_id` na activity exportada). Se o jogo ainda não foi preparado lá dentro, o próprio app leva o jogador até isso.
- Um jogo de app de vários jogos só entra na Biblioteca quando o jogador o adiciona; ter o Peanuts instalado não significa ter 153 jogos.

## Veredito (automático; a nota do jogador manda)

Primeira regra que bate:

1. Nota do jogador → Vale a pena · Com ressalvas · Não vale.
2. Android menor que o `minSdk`, ou nenhum ABI em comum → **Não roda aqui**, com o motivo.
3. Memória pedida (só valor conferido) maior que a do aparelho → **Pede N GB**. É aviso, não bloqueio.
4. Sem avaliação de jogabilidade (fontes `github-*`) → **Sem avaliação**.
5. `playable` → Vale a pena; parado há mais de 1 ano → Com ressalvas. `partial` → Com ressalvas. `experimental` → Ainda é cedo.

O motivo sempre aparece escrito. Nunca se diz "roda bem": no máximo "deve rodar", porque ninguém testou.

## Dados

O robô do `ports-catalogue` passa a gerar também `android.json` (o Hydra não lê esse arquivo):

```json
{ "schema": 1, "updatedAt": "ISO",
  "ports": { "<id do port>": { "package": "…", "minSdk": 29, "abis": ["arm64-v8a"], "vulkan": true,
      "release": { "tag": "v1.3", "publishedAt": "ISO", "url": "…apk", "size": 123, "versionName": "1.3", "versionCode": 13 },
      "screenshots": ["https://…"] } },
  "apps": [ { "id": "peanuts-native", "name": "Peanuts Native", "repo": "igawa6/peanuts-native", "page": "https://…",
      "platform": "switch", "ramGb": 12, "minSdk": 33, "abis": ["arm64-v8a"], "package": "…", "release": { },
      "launch": { "class": "dev.peanuts.launch.LaunchActivity", "extra": "title_id" },
      "games": [ { "id": "0100646009FBE000", "name": "Dead Cells", "status": null } ] } ] }
```

Os requisitos vêm do próprio APK, lido por pedaços (Range): diretório do zip e `AndroidManifest.xml`, ~100 KB por APK. Só relê quando a release muda. O app embarca uma cópia, então a primeira abertura funciona sem rede e antes de o robô publicar.

## Telas

As do protótipo (Início, Descobrir, Biblioteca, Ajustes, Jogo, gaveta de Opções, confirmação, abrindo) mais: busca com teclado na tela, página do app de vários jogos, instalação com progresso e erro, "não abriu", primeiro uso. Deitado e em pé.

**Diferenças do protótipo, por verdade:** sai "horas jogadas" (o Android não informa sem permissão especial; fica "jogado ontem") e sai "falta o arquivo" (o launcher não enxerga dentro do port; a página do jogo diz que o arquivo é do jogador).

## Issues

Entram #2 (parcial: arte só de fontes sem chave nova), #3, #4, #5, #7, #9 e #10. Fica fora a #6 (desktop).

## Pronto quando

Instalado no Odin 2, só com o controle e depois só com o dedo: achar um jogo, entender o veredito, instalar, abrir, voltar no mesmo lugar, atualizar e desinstalar; girar o aparelho; abrir sem rede.
