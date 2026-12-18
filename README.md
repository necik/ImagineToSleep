# Imagine To Sleep

[![GitHub release](https://img.shields.io/github/v/release/necik/ImagineToSleep)](https://github.com/necik/ImagineToSleep/releases)
[![Downloads](https://img.shields.io/github/downloads/necik/ImagineToSleep/total)](https://github.com/necik/ImagineToSleep/releases)

An Android app that helps you fall asleep. It speaks random words at regular intervals and you picture each one. Unrelated images break the loop of worrying thoughts. The technique is known as *cognitive shuffle* (serial diverse imagining) and was described by Canadian cognitive scientist Luc Beaudoin.

## Features

- adjustable session length and an interval of 5–25 seconds per word
- more than 2,300 easy to picture words in each of six languages (Czech, English, French, German, Polish and Spanish): things, animals, places, people and activities; a word repeats only after all the others have been spoken
- words are read by the phone's voice even with the screen off; choice of voice (offline or online), speed, pitch and volume
- gradually quieter towards the end
- background sound: rain, brown noise or white noise
- your own words, and exclusion of words you don't want to hear
- sleep statistics
- a home screen widget to start with one tap
- user interface in the same six languages

## Privacy

The app has no internet permission and no ads. Online voices are provided by the system text-to-speech engine, which sends the spoken words to its provider; without a connection an offline voice is used.

## Requirements

Android 8.0 or newer and a text-to-speech voice installed for the chosen language.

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

The French, German, Polish and Spanish lists were translated from the English and Czech selection with the help of AI and checked against the same frequency lists and Wiktionary.

## Sound and font

- rain: [Stereo rain ambience](https://freesound.org/s/528811/), brianbaltar, CC0 (trimmed)
- font [Quicksand](https://github.com/andrew-paglinawan/QuicksandFamily), SIL OFL 1.1 (`licenses/Quicksand-OFL.txt`)

## License

[GNU GPL 3.0](LICENSE). Author: Jiří Nečas
