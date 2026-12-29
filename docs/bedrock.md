# Dunkle Formulare auf Bedrock

Bedrock-Spieler sehen unsere Menüs als Formulare. Mit dem Schalter `bedrock_forms` sind sie dunkel mit Türkis, alle anderen Formulare bleiben, wie sie sind. Anfangs aus.
**Noch auf keinem echten Gerät gesehen.**

## Einschalten

1. Core ab 5.1.0 und Resource Pack ab 4.3.0 installieren, neu starten. Zuerst das Pack veröffentlichen: Core bietet nur Pack-Releases an, in denen alle Dateien liegen.
2. `/update install resourcepack` legt `CyberEnte-ResourcePack-BedrockForms.mcpack` nach `plugins/CyberEnte-Core/bedrock-packs/`, mit automatischen Updates geschieht das
   von selbst. Ist der Updater aus, die Datei aus dem Release von Hand dorthin legen, **nicht** in den Ordner von Geyser.
3. `/core features enable bedrock_forms` (Permission `cyberente.features`) oder `"bedrockForms": {"enabled": true}` in `config.json`. Wirkt ohne Neustart für alle, die danach beitreten.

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
