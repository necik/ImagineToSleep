# Imagine To Sleep

[![GitHub release](https://img.shields.io/github/v/release/necik/ImagineToSleep)](https://github.com/necik/ImagineToSleep/releases)
[![Downloads](https://img.shields.io/github/downloads/necik/ImagineToSleep/total)](https://github.com/necik/ImagineToSleep/releases)

An Android app that helps you fall asleep. It speaks random words at regular intervals and you picture each one. Unrelated images break the loop of worrying thoughts. The technique is known as *cognitive shuffle* (serial diverse imagining) and was described by Canadian cognitive scientist Luc Beaudoin.

In Czech and Slovak the app is called **Usínátor**.

Website with download and installation guide: **https://imaginetosleep.pages.dev** (in Czech: **https://usinator.cz**)

## Features

- adjustable session length and an interval of 5–25 seconds per word
- more than 2,300 easy to picture words in each of eleven languages (Czech, Dutch, English, French, German, Italian, Polish, Portuguese, Slovak, Spanish and Ukrainian): things, animals, places, people and activities; a word repeats only after all the others have been spoken
- words are read by the phone's voice even with the screen off; choice of voice (offline or online), speed, pitch and volume
- gradually quieter towards the end
- background sound: rain, brown noise or white noise
- your own word sets, shared by all languages: type in words or phrases, or import them from a text file (separated by commas, semicolons or new lines); export a set to a file
- exclusion of default words you don't want to hear
- sleep statistics
- a home screen widget to start with one tap
- user interface in the same eleven languages

## Privacy

The app has no internet permission and no ads. Online voices are provided by the system text-to-speech engine, which sends the spoken words to its provider; without a connection an offline voice is used.

## Requirements

Android 8.0 or newer and a text-to-speech voice installed for the chosen language.

## Getting other voices

The app does not have voices of its own. The words are read by a separate *speech app* on your phone (Android calls it the text-to-speech engine). Most phones come with Google's speech app, Samsung phones also with Samsung's. Each speech app has its own voices, so installing another one is the way to get a different voice, for example a male one. Google and Samsung offer only one Czech voice, a female one.

**Recommended: [BookFusion Voice](https://play.google.com/store/apps/details?id=com.bookfusion.voice).** It is free, works without an internet connection once a voice is downloaded, and has very natural voices for many languages. The best ones are the *Supertonic* voices, which include several Czech voices, male and female.

Another free option for Czech is [RHVoice](https://play.google.com/store/apps/details?id=com.github.olga_yakovleva.rhvoice.android), with a male Czech voice (Zdeněk).

How to switch to another speech app:

1. Install the speech app from Google Play.
2. Open it and download a voice for your language there (in BookFusion Voice, pick a Supertonic voice).
3. In Imagine To Sleep, go to **Settings → Voice** and tap **Phone speech settings**. If the button does not take you there, open the phone's Settings and search for "text-to-speech".
4. Under **Preferred engine**, choose the new speech app. The exact wording differs between phones.
5. Go back to Imagine To Sleep. In **Settings → Voice** it now shows which speech app provides the voices, and you can tap the voices to hear them.

To return to the original voice, choose the original speech app (for example Google) in step 4.

Samsung's speech app cannot be used: since One UI 7 (Android 15) Samsung lets only selected apps use it. If it is the preferred engine, Android reads with Google's speech app instead, and **Settings → Voice** says so.

## Building

You need JDK 17 and Android SDK 35.

```
gradlew assembleDebug
gradlew testDebugUnitTest
```

A signed release (`gradlew assembleRelease`) reads its signing details from `keystore.properties`, which is not part of the repository. Without it, an unsigned APK is built.

On Windows, the tests fail if the path to your home folder contains non-ASCII characters. Setting `GRADLE_USER_HOME` to a folder with an ASCII-only path helps.

## Word lists

The selection is in the `wordlists` folder, the final lists in `app/src/main/assets`. Candidates were picked by frequency and meaning with `tools/candidates.py`; from them, concrete, familiar and calm words were chosen with the help of AI and others were added. `tools/verify.py` checked that every word appears in the source data. How to add a language is described in [wordlists/README.md](wordlists/README.md).

Sources:

- [FrequencyWords](https://github.com/hermitdave/FrequencyWords), Hermit Dave, based on OpenSubtitles, CC BY-SA 4.0
- [Wiktionary](https://en.wiktionary.org) via [kaikki.org](https://kaikki.org/dictionary/), CC BY-SA
- [WordNet 3.1](https://wordnet.princeton.edu), © Princeton University

The Dutch, French, German, Italian, Polish, Portuguese (Brazilian), Slovak, Spanish and Ukrainian lists were translated from the English and Czech selection with the help of AI and checked against the same frequency lists and Wiktionary.

## Website

The static website in `website/` is published by Cloudflare Pages, connected to this repository (output directory `website`, no build command), on every push to `main`. It is served at imaginetosleep.pages.dev and usinator.cz; on usinator.cz it is always in Czech unless `?lang=` says otherwise. Each language has its own address for search engines (Czech `www.usinator.cz/`, Slovak `www.usinator.cz/?lang=sk`, English `imaginetosleep.pages.dev/`, others `imaginetosleep.pages.dev/?lang=xx`), announced by hreflang links, a canonical link set by `app.js` and `sitemap.xml`.

- Texts in all languages live in `tools/website_texts.py`. Run `python tools/website_texts.py` after changing them or the app's strings: it writes `website/i18n.js` (button names and the technique description come from `strings.xml`) and the English text in `website/index.html`.
- The language follows the browser, with English as fallback; the visitor can switch it. The download button points to the APK of the latest release (GitHub API).
- Visits are counted by Cloudflare Web Analytics, separately for each domain: on usinator.cz by the automatic setup of the Cloudflare proxy, on imaginetosleep.pages.dev by the script added in `app.js`. Keep Web Analytics off in the Pages project: it adds a second script on usinator.cz and the visits there stop being counted.
- Screenshots: `./gradlew -I C:/android_projects/gradle-home/init.gradle testDebugUnitTest --tests '*WebsiteShots*' -Proborazzi.test.record=true` writes them to `app/build/screenshots/web/`; copy them to `website/img/`.

## Sound and font

- rain: [Stereo rain ambience](https://freesound.org/s/528811/), brianbaltar, CC0 (trimmed)
- font [Quicksand](https://github.com/andrew-paglinawan/QuicksandFamily), SIL OFL 1.1 (`licenses/Quicksand-OFL.txt`)

## License

[GNU GPL 3.0](LICENSE). Author: Jiří Nečas
