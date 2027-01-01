# Dunkle Formulare auf Bedrock

Bedrock-Spieler sehen unsere Menüs als Formulare. Mit dem Schalter `bedrockForms` sind sie dunkel mit Türkis, alle anderen Formulare bleiben, wie sie sind. Anfangs aus.
**Noch auf keinem echten Gerät gesehen.**

## Einschalten

1. Core ab 5.1.0 und Resource Pack ab 4.3.0 installieren, neu starten. Zuerst das Pack veröffentlichen: Core bietet nur Pack-Releases an, in denen alle Dateien liegen.
2. `/update install resourcepack` legt `CyberEnte-ResourcePack-BedrockForms.mcpack` nach `plugins/CyberEnte-Core/bedrock-packs/`, mit automatischen Updates geschieht das
   von selbst. Ist der Updater aus, die Datei aus dem Release von Hand dorthin legen, **nicht** in den Ordner von Geyser.
3. `/core features enable bedrock_forms` (Permission `cyberente.features`) oder `"bedrockForms": true` in `config.json`. Wirkt ohne Neustart für alle, die danach beitreten.

Geyser muss als Plugin auf diesem Server laufen, nicht auf einem Proxy.

## Ausschalten

`/core features disable bedrock_forms`. Ab dem nächsten Formular ist alles wie vorher, auch für Spieler, die das Pack schon haben. Wer neu beitritt, bekommt es nicht mehr.

## Wie es geht

- **Zeichen:** `menu/BedrockForms` hängt `§o§l§k§l§o` an den Titel, das Pack erkennt daran unsere Formulare. Dahinter steht kein Text, man sieht es also auch ohne Pack nicht.
- **Wer es bekommt:** nur Bedrock-Spieler, denen Geyser das Pack beim Beitritt gegeben hat (`platform/BedrockPacks`). Core gibt es Geyser selbst, je Spieler und nur bei
  eingeschaltetem Schalter. Andere Plugins fragen `core.getBedrockPacks().version(spieler, BedrockPacks.CYBERENTE)`.
- **Grenze:** Steht in Geysers `config.yml` `force-resource-packs: false`, darf ein Spieler die Packs ablehnen, und Geyser sagt es nicht. Der Standard ist `true`, so lassen.
- **Fehler:** Ändert Geyser seine Schnittstelle oder ist das Pack kaputt, bleiben die üblichen Formulare, und im Log steht einmal eine Warnung. Niemand fliegt deshalb raus.
  Geprüft sind die Schnittstellen von Geyser 2.12.2 und 2.13.0.

## Lange Hinweise am Gerät prüfen

Ein Knopf hat auf Bedrock Platz für zwei Zeilen. Längere [Hinweise](menus.md#menüs) stehen deshalb im Text darüber oder hinter „Erklärungen“, mit und ohne dunkle Formulare. Auf einem
Handy ansehen:

- `/space features`, eine Gruppe mit langem Hinweis, etwa mit Akku: Er steht über den Knöpfen und ist ganz zu lesen, der erste Knopf ist ohne Scrollen zu sehen.
- `/core features`: Der Knopf „Erklärungen“ steht unter den Gruppen, öffnet die Liste und führt mit „Zurück“ und X wieder ins Menü.
- Ein Hinweis mit 40 bis 90 Zeichen auf einem Knopf: Ist er abgeschnitten, in `BedrockHints` die Grenze `MAX_ON_BUTTON` senken, etwa auf 35.
