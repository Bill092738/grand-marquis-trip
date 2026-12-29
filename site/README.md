# The web page

<https://bill092738.github.io/grand-marquis-trip/>: what the app is, its display to try, and a receipt.
The QR code on every trip receipt leads here (`core/Site.kt`). A static page on GitHub Pages with no
server of its own.

It is written in Kotlin/JS with IBM's [Carbon Design System](https://github.com/carbon-design-system/carbon)
(`@carbon/web-components`, `@carbon/styles`), like the pages of
[MinePractice](https://github.com/Bill092738/MinePractice/tree/main/site) and
[HK Night Bus](https://github.com/Bill092738/hk-night-bus/tree/main/site), here in the black and white of the app.

## Developing

Needs a JDK, 17 or newer; the one inside Android Studio will do. Gradle fetches Node.js itself. The same in
PowerShell and other shells, from the root of the repository:

```sh
./gradlew -p site site                         # build/site, as deployed
./gradlew -p site jsBrowserDevelopmentRun -t   # http://localhost:8080, reloads on save
```

It is a Gradle build of its own, so that the page needs no Android SDK and the app no Kotlin/JS. Versions
come from the app's `gradle/libs.versions.toml`.

## How it works

| File | What it is |
| --- | --- |
| `src/jsMain/resources/index.html` | The page in English. `{{version}}` is the app's, filled in when building |
| `src/jsMain/resources/styles.scss` | Carbon's theme and grid, with the look of the app on top |
| `src/jsMain/kotlin/Main.kt` | Carbon's components and the language |
| `src/jsMain/kotlin/Strings.kt` | The Chinese, by the `data-i18n` keys in `index.html`. The build fails if one is missing |
| `src/jsMain/kotlin/Display.kt` | The display and its keys |
| `src/jsMain/kotlin/Drive.kt` | An invented drive in place of GPS |
| `src/jsMain/kotlin/Slip.kt` | The receipt |

- **The app's own code.** Distance, climb, headings, the rows of the receipt and the QR code are compiled
  from the app's `core/` (the list is in `build.gradle.kts`). Those files must do without Android and Java.
- **`?lang=zh`** or `?lang=en` sets the language, otherwise the browser does.
- **Fonts.** `dots-latin.woff2` and `dots-zh.woff2` are cut from the app's `dots.ttf`; the second is only
  fetched where there is Chinese. After a change to the font, with fonttools and brotli:

  ```sh
  pyftsubset app/src/main/res/font/dots.ttf --flavor=woff2 --output-file=site/src/jsMain/resources/dots-latin.woff2 --unicodes=U+20-7E,A0-FF,2013-2026,20AC,2190-2193,25A0-25CF
  pyftsubset app/src/main/res/font/dots.ttf --flavor=woff2 --output-file=site/src/jsMain/resources/dots-zh.woff2 --unicodes=U+3000-303F,4E00-9FFF,FF00-FFEF
  ```

- **`preview.png`** is what chat apps show for a link: the top of the page.
- **Deployment.** `.github/workflows/pages.yml` runs on every push to `main`. Under Settings, Pages, the
  source has to be "GitHub Actions".
