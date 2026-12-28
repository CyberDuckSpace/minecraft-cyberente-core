# ❓ Hilfe für Spieler

Dieselben Texte wie `/cyberente help <thema>` im Spiel (`src/main/resources/storage/help.json`). Themen und Zeilen fehlen
dort, solange Geld, Bank, Netzwerk, Party oder das Aussehen der Namen aus sind.

## ⚙️ Einstellungen – `/cyberente help settings` (oder `einstellungen`)

- `/settings` zeigt, was du für dich einstellen kannst.
- Art der Menüs: als Formular, als Inventar oder im Chat zum Anklicken. Direkt geht es mit
  `/settings menu <dialog|chest|chat>`.
- Die Wahl gilt für alle Menüs auf diesem Server. Menüs mit Eingabefeldern bleiben Formulare. Den Chat gibt es nur auf Java.
- Aussehen deines Namens: fertige Farben und Verläufe oder ein eigener Stil mit Tags wie `<gradient:#00e5ff:#69f0ae><bold>`. Zu
  sehen im Chat, in der Spielerliste und in Meldungen.
- Bist du in einer Party, steht ein Zeichen neben deinem Namen. Das schaltest du mit „Party am Namen zeigen“ ab.

## 💰 Geld – `/cyberente help money` (oder `geld`, `coins`)

- `/money` zeigt dein Geld.
- `/pay <spieler> <betrag>` gibt einem Spieler davon, auch wenn er offline ist.
- Geld bekommst du zum Start, jeden Tag beim Betreten und für aktive Spielzeit.
- Mit einer Bank hat jeder Server eigenes Geld. `/bank` oder ein Klick auf die Bank-Figur öffnet sie: auf einem Server
  einzahlen, auf dem anderen abheben.

## 🌐 Server wechseln – `/cyberente help server` (oder `netzwerk`)

- `/server` zeigt alle Server. Ein Klick bringt dich hin, auch über das Schnellmenü oder eine Figur in der Welt.
- `/server tp <name>` wechselt direkt, `/server list` zeigt, wer wo spielt.
- Der Chat kommt auf allen Servern an. Inventar, Homes und Welten hat jeder Server für sich.

## 🎉 Party – `/cyberente help party`

- `/party` (kurz `/p`) öffnet das Menü. `/party invite <spieler>` lädt jemanden ein, auch von einem anderen Server. Bis zu
  8 Spieler passen hinein.
- Eine Einladung gilt 60 Sekunden: anklicken oder `/party accept` und `/party deny`.
- `/pc <text>` schreibt nur an deine Party. `/party list` zeigt, wer dabei ist und wo.
- Wechselt der Leiter den Server, kommen alle auf seinem Server mit. `/party follow` schaltet das für dich aus und wieder an.
- Der Leiter macht mit `/party promote` Co-Leiter und übergibt mit `/party transfer` die Leitung. Co-Leiter laden ein, werfen
  mit `/party kick` hinaus und ändern `/party settings`.
- Mitglieder können sich nicht verletzen, außer es ist eingeschaltet. Wer 30 Minuten offline ist, ist nicht mehr dabei.
  `/party leave` verlässt die Party.

## 🔄 Updates und Neustart (nur OPs) – `/cyberente help update` (oder `updates`)

- Bei einer Neuinstallation ist der Updater an, auf bestehenden Servern bleibt die Einstellung. Einschalten mit `/cyberente update enable` (gilt sofort und wird in
  `updater.json` gespeichert) oder `enabled` in `updater.json` auf `true` setzen und neu starten.
- Beim Start und danach alle 8 Stunden (`checkOnStart` und `checkIntervalMinutes` in `updater.json`, 0 = nicht regelmäßig)
  prüft das Plugin, ob es neue Versionen gibt: CyberEnte mit Core und Space (GitHub), weitere Plugins aus `updater.json` (Modrinth/GitHub/direkter Link) und das Resource Pack. OPs bekommen
  beim Join einen Hinweis – nur die Einträge mit Update, je eine Zeile.
- `/cyberente update` zeigt nur die Einträge mit Update aus der letzten Prüfung, je eine Zeile mit **[installieren]**
  zum Anklicken (Hover: Quelle und Zustand; Bedrock: der Befehl zum Abtippen). Ist alles aktuell, kommt nur eine Zeile
  mit der Anzahl (Hover: wann geprüft wird). `/cyberente update list [seite]` zeigt alle Einträge mit Version, Quelle
  und Zustand, seitenweise zum Blättern. `/cyberente update help` listet alle Update-Befehle, die du benutzen darfst.
- `/cyberente update check` prüft jetzt, installiert danach wie die automatische Prüfung alles mit
  `autoUpdate: true` und zeigt wie `/cyberente update`, was noch offen ist; automatisch Installiertes steht in einer
  Zeile (Details im Hover).
- `/cyberente update info <eintrag>` zeigt für einen Eintrag alle Schalter, die Quelle, installierte und verfügbare
  Version der letzten Prüfung und die Backups. Mit Schalter-Recht schaltest du die Schalter per Klick um
  (Bedrock: Knöpfe im Formular).
- Installiert wird mit `/cyberente update install <ziel|all>` und nur mit Prüfsumme. Automatisch
  Einträge mit `autoUpdate: true` (Standard an; `/cyberente update autoupdate <eintrag|all> on|off`).
  Vorabversionen nur mit den gewählten Arten in `preReleases` (Standard keine;
  `/cyberente update prereleases <eintrag|all> beta,rc` bzw. `none`; Arten `alpha`, `beta`, `rc`, `snapshot`, `any`). Auch eine neue Hauptversion wird installiert, außer
  mit `majorUpdates: false` (`/cyberente update majorupdates <eintrag|all> on|off`), dann nur gemeldet.
  `/cyberente update notify <eintrag|all> off` = Eintrag gar nicht mehr beachten.
- Plugins landen in `plugins/update/` und werden beim nächsten Neustart aktiv; die alte Jar liegt dann in
  `plugins/CyberEnte-Core/backup/`. Backups älter als `backupRetentionDays` (Standard 7, 0 = nie) löscht der Updater,
  das jüngste je Datei bleibt.
- Fehlt ein Plugin mit `installMissing: true` (Standard bei CyberEnte, Space, Geyser, Floodgate, ViaVersion und ViaBackwards;
  `/cyberente update installmissing <plugin|all> on|off`), installiert der Updater es nach denselben Regeln direkt in
  `plugins/`; die Liste zeigt es als „nicht installiert“.
- Resource Pack: Java-Spieler bekommen das neue Pack beim nächsten Join, die Bedrock-Dateien liegen bei
  Geyser und brauchen einen Neustart.
- Server-Software (Paper/Folia, Recht `cyberente.update.server`), nur per Befehl: `/cyberente update server` zeigt den
  neuesten Build der laufenden Minecraft-Version und neuere Versionen. `/cyberente update server install` installiert
  den neuesten Build der laufenden Version, `/cyberente update server install <version>` wechselt nach einem Hinweis
  (Welten, Plugins, Backup) und `confirm` auf eine neue Minecraft-Version. Die Server-Jar wird unter ihrem Namen
  ersetzt (die alte liegt in `plugins/CyberEnte-Core/backup/`) und wirkt erst nach dem Neustart. Nur stabile Builds, außer
  `server.preReleases` erlaubt beta/alpha (`/cyberente update prereleases server beta`).
- Bis zum Neustart erinnert dich ein Hinweis beim Join. `/cyberente restart [sekunden|cancel]` beendet
  den Server mit Countdown (Standard 30 Sekunden); das Panel startet ihn danach neu.
- Automatischer Neustart nach automatischen Installationen (Standard aus): `/cyberente update autorestart empty on|off`
  = Neustart, wenn eine Minute niemand online war; `/cyberente update autorestart countdown on|off` = Neustart mit
  angekündigtem Countdown (3 Minuten), wenn Spieler online sind. Beide an: leer nach der Minute, sonst Countdown. Nie während einer Installation oder Welt-Aktion; `/cyberente restart cancel` bricht ab.
