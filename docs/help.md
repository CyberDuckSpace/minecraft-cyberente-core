# ❓ Hilfe für Spieler

Dieselben Texte wie `/cyberente help <thema>` im Spiel (`src/main/resources/storage/help.json`). Themen und Zeilen fehlen
dort, solange Geld, Bank, Geld als Item, Netzwerk, Party, Whitelist oder das Aussehen der Namen aus sind.

## 🔌 Funktionen schalten – `/cyberente help core` (oder `schalter`)

- `/core features`, `/cyberente features` und `/space features` öffnen dasselbe Fenster, jedes beim eigenen Plugin. Oben wechselst
  du zwischen den Plugins.
- Anklicken schaltet um. Beim Drüberfahren steht, was die Funktion tut und ob sie erst nach einem Neustart wirkt.
- Direkt geht es mit `/core features enable <funktion>` und `disable`, genauso bei den anderen beiden.

## ⚙️ Einstellungen – `/cyberente help settings` (oder `einstellungen`)

- `/settings` zeigt, was du für dich einstellen kannst.
- Art der Menüs: als Formular, als Inventar oder im Chat zum Anklicken. Direkt geht es mit
  `/settings menu <dialog|chest|chat>`.
- Hast du das CyberEnte Java-Addon, öffnen sich Menüs im eigenen Fenster der Mod. Unter „Art der Menüs“ steht es als „Fenster der Mod“ neben Formular, Inventar und Chat, auch als `/settings menu mod`.
- Die Wahl gilt auf diesem Server (mit `settings` in einer Gruppe von `network.server.sync` auf allen der Gruppe) als Standard für alle Menüs. Menüs mit Eingabefeldern sind immer ein Formular oder
  das Fenster der Mod. Den Chat gibt es nur auf Java.
- Unter „Einzelne Bereiche“ wählst du für jeden Bereich etwas Eigenes, zum Beispiel Party und Freunde als Inventar und den Rest als Formular.
- Aussehen deines Namens: fertige Farben und Verläufe oder ein eigener Stil mit Tags wie `<gradient:#00e5ff:#69f0ae><bold>`. Zu
  sehen im Chat, in der Spielerliste und in Meldungen.
- Mit dem CyberEnte Java-Addon sieht man über deinem Kopf denselben Namen. Ohne das Addon und auf Bedrock geht dort nur eine einfache Farbe, wählbar mit
  „Farbe über deinem Kopf“.
- Bist du in einer Party, steht ein Zeichen neben deinem Namen. Das schaltest du mit „Party am Namen zeigen“ ab.

## 💰 Geld – `/cyberente help coins` (oder `geld`)

- `/coins` zeigt dein Geld. Große Beträge sind gekürzt: 1,5k sind 1.500, 2M sind 2.000.000.
- `/coins history` zeigt, woher dein Geld kam und wohin es ging, das Neueste zuerst. Ein Klick auf eine
  Buchung zeigt Uhrzeit, Server und Kontostand.
- `/coins top` zeigt die reichsten Spieler.
- `/coins pay <spieler> <betrag>` oder kurz `/pay` gibt einem Spieler davon, auch wenn er offline ist.
- Geld bekommst du zum Start, jeden Tag beim Betreten und für aktive Spielzeit.
- Jeder Spielmodus hat eine eigene Tasche, die Bank ist für alle dieselbe: in einem einzahlen, im anderen abheben. Münzen gelten nur in
  dem Modus, aus dem sie sind.
- Mit einer Bank hat jeder Server eigenes Geld. `/bank` oder ein Klick auf die Bank-Figur öffnet sie: auf einem Server
  einzahlen, auf dem anderen abheben.
- `/coins withdraw` macht aus Geld ein Item, zum Weitergeben oder Aufheben. Rechtsklick zahlt es wieder ein, das geht nur einmal:
  Kopien sind nichts wert.

## 🌐 Server wechseln – `/cyberente help server` (oder `netzwerk`)

- `/server` zeigt alle Server. Ein Klick bringt dich hin, auch über das Schnellmenü oder eine Figur in der Welt.
- `/server tp <name>` wechselt direkt, `/server list` zeigt, wer wo spielt, ein Klick bringt dich hin.
- Der Chat kommt auf allen Servern an. Inventar, Homes und Welten hat jeder Server für sich.

## 🎉 Party – `/cyberente help party`

- `/party` (kurz `/p`) öffnet das Menü. `/party invite <spieler>` lädt jemanden ein, auch von einem anderen Server. Bis zu
  8 Spieler passen hinein.
- Eine Einladung gilt 60 Sekunden: anklicken oder `/party accept` und `/party deny`.
- `/pc <text>` schreibt nur an deine Party. `/party list` zeigt, wer dabei ist und wo; der Leiter
  verwaltet dort die Mitglieder.
- Wechselt der Leiter den Server, kommen alle auf seinem Server mit. `/party follow` schaltet das für dich aus und wieder an.
- Der Leiter macht mit `/party promote` Co-Leiter und übergibt mit `/party transfer` die Leitung. Co-Leiter laden ein, werfen
  mit `/party kick` hinaus und ändern `/party settings`.
- Mitglieder können sich nicht verletzen, außer es ist eingeschaltet. Wer 30 Minuten offline ist, ist nicht mehr dabei.
  `/party leave` verlässt die Party.

## 🧍 NPCs (nur OPs) – `/cyberente help npc` (oder `npcs`)

- `/npc create <art> [ziel]` stellt an deinem Platz einen NPC auf: `server <name>` wechselt den Server, `bank` öffnet die Bank,
  `command <befehl>` führt einen Befehl aus.
- Ein Befehl läuft mit den Rechten dessen, der klickt. Mit `/npc create command admin <befehl>` führt ihn die Konsole aus.
  `{player}` wird durch den Namen des Spielers ersetzt.
- Sieh einen NPC an, um ihn zu ändern: `/npc set <art> [ziel]` gibt ihm eine neue Aufgabe, `/npc name <text>` einen Namen,
  `/npc skin <aussehen>` ein anderes Aussehen. Ohne Text und mit `default` ist er wieder wie üblich.
- `/npc list` zeigt alle NPCs, ein Klick bringt dich hin. `/npc remove` entfernt den, den du ansiehst, sonst den nächsten, auf den du
  in 30 Sekunden rechts klickst.

## 📋 Whitelist (nur OPs) – `/cyberente help whitelist`

- `/whitelist` zeigt, wer auf den Server darf. Ein Klick auf einen Namen nimmt ihn herunter. Die Liste gilt für alle verbundenen
  Server, außer ein Server hat seine eigene.
- `/whitelist add <spieler>` und `remove <spieler>` gehen auch für Spieler, die noch nie hier waren. Namen von Bedrock beginnen mit
  einem Punkt.
- Wer entfernt wird und gerade spielt, muss gehen. OPs kommen immer herein.
- `/whitelist on` und `off` schalten sie an und aus. `/whitelist reload` liest sie sofort neu, sonst geht das von selbst alle
  5 Sekunden.

## 🔄 Updates und Neustart (nur OPs) – `/cyberente help update` (oder `updates`)

- Bei einer Neuinstallation ist der Updater an, auf bestehenden Servern bleibt die Einstellung. Einschalten mit `/update enable` (gilt sofort und wird in
  `updater.json` gespeichert) oder `enabled` in `updater.json` auf `true` setzen und neu starten.
- Beim Start und danach alle 8 Stunden (`checkOnStart` und `checkIntervalMinutes` in `updater.json`, 0 = nicht regelmäßig)
  prüft das Plugin, ob es neue Versionen gibt: CyberEnte mit Core und Space (GitHub), weitere Plugins aus `updater.json` (Modrinth/GitHub/direkter Link) und das Resource Pack. OPs bekommen
  beim Join einen Hinweis – nur die Einträge mit Update, je eine Zeile.
- `/update` öffnet ein Menü mit dem, was es seit der letzten Prüfung zu tun gibt, `/update list` mit allen Einträgen. Ein Klick auf
  einen Eintrag zeigt Quelle, Zustand, Backups und Schalter, dort installierst du auch das Update. Wie das Menü aussieht, wählst du
  in `/settings`, die Konsole bekommt Text. `/update help` listet alle Update-Befehle, die du benutzen darfst.
- `/update check` prüft jetzt, installiert danach wie die automatische Prüfung alles mit
  `autoUpdate: true` und schreibt in den Chat, was noch offen ist; automatisch Installiertes steht in einer
  Zeile (Details im Hover).
- `/update info <eintrag>` zeigt für einen Eintrag alle Schalter, die Quelle, installierte und verfügbare
  Version der letzten Prüfung und die Backups. Mit Schalter-Recht schaltest du die Schalter dort um.
- Installiert wird mit `/update install <ziel|all>` und nur mit Prüfsumme. Automatisch
  Einträge mit `autoUpdate: true` (Standard an; `/update autoupdate <eintrag|all> on|off`).
  Vorabversionen nur mit den gewählten Arten in `preReleases` (Standard keine;
  `/update prereleases <eintrag|all> beta,rc` bzw. `none`; Arten `alpha`, `beta`, `rc`, `snapshot`, `any`). Auch eine neue Hauptversion wird installiert, außer
  mit `majorUpdates: false` (`/update majorupdates <eintrag|all> on|off`), dann nur gemeldet.
  `/update notify <eintrag|all> off` = Eintrag gar nicht mehr beachten.
- Plugins landen in `plugins/update/` und werden beim nächsten Neustart aktiv; die alte Jar liegt dann in
  `plugins/CyberEnte-Core/backup/`. Backups älter als `backupRetentionDays` (Standard 7, 0 = nie) löscht der Updater,
  das jüngste je Datei bleibt.
- Fehlt ein Plugin mit `installMissing: true` (Standard bei CyberEnte, Space, Geyser, Floodgate, ViaVersion und ViaBackwards;
  `/update installmissing <plugin|all> on|off`), installiert der Updater es nach denselben Regeln direkt in
  `plugins/`; die Liste zeigt es als „nicht installiert“.
- Resource Pack: Java-Spieler bekommen das neue Pack beim nächsten Join, die Bedrock-Dateien liegen bei
  Geyser und brauchen einen Neustart. Lehnt jemand es ab oder lädt es auch
  beim zweiten Versuch nicht, steht im Chat ein Link dazu.
- Server-Software (Paper/Folia, Recht `cyberente.update.server`), nur per Befehl: `/update server` zeigt den
  neuesten Build der laufenden Minecraft-Version und neuere Versionen. `/update server install` installiert
  den neuesten Build der laufenden Version, `/update server install <version>` wechselt nach einem Hinweis
  (Welten, Plugins, Backup) und `confirm` auf eine neue Minecraft-Version. Die Server-Jar wird unter ihrem Namen
  ersetzt (die alte liegt in `plugins/CyberEnte-Core/backup/`) und wirkt erst nach dem Neustart. Nur stabile Builds, außer
  `server.preReleases` erlaubt beta/alpha (`/update prereleases server beta`).
- Bis zum Neustart erinnert dich ein Hinweis beim Join. `/cyberente restart [sekunden|now|cancel]` beendet
  den Server mit Countdown (Standard 30 Sekunden), mit `now` sofort; das Panel startet ihn danach neu.
- Automatischer Neustart nach automatischen Installationen (Standard aus): `/update autorestart empty on|off`
  = Neustart, wenn eine Minute niemand online war; `/update autorestart countdown on|off` = Neustart mit
  angekündigtem Countdown (3 Minuten), wenn Spieler online sind. Beide an: leer nach der Minute, sonst Countdown. Nie während einer Installation oder Welt-Aktion; `/cyberente restart cancel` bricht ab.
