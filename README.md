# Ports

Launcher Android de ports recompilados e decompilados, feito para portáteis: descobre quais jogos já rodam nativos, diz quais valem a pena no seu aparelho, instala, abre e cuida deles depois. Não contém nenhum dado de jogo.

- O que é e por quê: [`VISION.md`](VISION.md) · desenho da v2: [`docs/v2/DESENHO.md`](docs/v2/DESENHO.md)
- O que já foi decidido: [`DECISIONS.md`](DECISIONS.md)
- Como funciona por dentro: [`ARCHITECTURE.md`](ARCHITECTURE.md)
- Situação atual: [`STATUS.md`](STATUS.md) · [`ROADMAP.md`](ROADMAP.md)
- Regras pra IA: [`AGENTS.md`](AGENTS.md)

## App

```sh
cd android
./gradlew :core:test :app:assemblePrevia     # "Ports 2", instala ao lado do app antigo
adb install -r app/build/outputs/apk/previa/app-previa.apk
```

Precisa do JDK 17. Se o caminho em `gradle.properties` não existir no seu PC, acrescente `-Dorg.gradle.java.home=<JDK 17>`.

| Variante | Pacote | Pra quê |
|---|---|---|
| `previa` | `app.ports.launcher.v2` | testar no aparelho, igual à final |
| `debug` | `app.ports.launcher.dev` | desenvolver; aceita um `ports-catalogue.json` na pasta externa do app |
| `release` | `app.ports.launcher` | publicar |

## O que é gerado

| Saída | Como gerar |
|---|---|
| Ícones e botões do controle (`res/drawable/ph_*`, `bt_*`) | `npm install && node ferramentas/icones.mjs` |
| Peças 3D (`assets/3d`, `res/drawable-nodpi/peca_*`) | `ferramentas/3d/gerar.sh` (Blender por flatpak e ImageMagick) |
| Sons (`assets/sons`) | `laboratorio/sons/para-o-app.sh` (numpy e ffmpeg); página pra ouvir: `laboratorio/sons/montar.sh saida.html` |
| Lista embutida (`assets/ports-catalogue.json`, `assets/android.json`) | copiar do [`ports-catalogue`](https://github.com/victormoraesaraujo343/ports-catalogue) |

## Lab

`npm run lab` abre os protótipos. O da v2 fica em `/laboratorio/v2/index.html`; vale como ponto de partida visual, porque o app já foi além dele (D-014 e D-016).
