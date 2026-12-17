# Imagine To Sleep

Aplikace pro Android, která pomáhá usnout. V pravidelných intervalech vyslovuje náhodná slova a vy si každé z nich představíte. Nesouvisející obrazy přeruší kolotoč myšlenek. Technika je známá jako *cognitive shuffle* (serial diverse imagining).

## Funkce

- nastavitelná doba čtení a interval 5–25 sekund na slovo
- přes 2 000 snadno představitelných podstatných jmen v češtině i v angličtině; slovo se zopakuje, až když zazní všechna ostatní
- čtení hlasem telefonu i při zhasnutém displeji, výběr hlasu (offline i online), rychlost, výška, hlasitost
- postupné ztišení na konci
- zvuk na pozadí: déšť, hnědý nebo bílý šum
- vlastní slova a vyřazení slov, která nechcete slyšet
- statistika usínání
- widget pro spuštění jedním klepnutím

Aplikace nemá oprávnění k internetu. Online hlasy stahuje systémový TTS engine, který jim posílá čtená slova; bez připojení se použije offline hlas. Vyžaduje Android 8.0 nebo novější a v telefonu nainstalovaný hlas pro zvolený jazyk.

## Sestavení

Je potřeba JDK 17 a Android SDK 35.

```
gradlew assembleDebug
gradlew testDebugUnitTest
```

Podepsané vydání (`gradlew assembleRelease`) čte údaje ze souboru `keystore.properties`, který není součástí repozitáře. Bez něj vznikne nepodepsané APK.

Na Windows testy nefungují, pokud je v cestě k domovské složce diakritika. Pomůže nastavit proměnnou `GRADLE_USER_HOME` na složku bez diakritiky.

## Slovníky

Výběr slov je ve složce `wordlists`, výsledné seznamy v `app/src/main/assets`. Kandidáti byli vybráni podle četnosti a významu skriptem `tools/kandidati.py`, z nich byla s pomocí AI vybrána konkrétní, známá a klidná slova a doplněna další. Skript `tools/overeni.py` ověřil, že se každé slovo vyskytuje ve zdrojových datech.

Zdroje:

- [FrequencyWords](https://github.com/hermitdave/FrequencyWords), Hermit Dave, podle OpenSubtitles, CC BY-SA 4.0
- [Wikislovník](https://en.wiktionary.org) přes [kaikki.org](https://kaikki.org/dictionary/), CC BY-SA
- [WordNet 3.1](https://wordnet.princeton.edu), © Princeton University

## Zvuk a písmo

- déšť: [Stereo rain ambience](https://freesound.org/s/528811/), brianbaltar, CC0 (sestříháno)
- písmo [Quicksand](https://github.com/andrew-paglinawan/QuicksandFamily), SIL OFL 1.1 (`licenses/Quicksand-OFL.txt`)

## Licence

[GNU GPL 3.0](LICENSE). Autor: Jiří Nečas
