# CyberEnte-Core – Hinweise für KI-Agenten

Core ist Submodul von [minecraft-cyberente](https://github.com/CyberDuckSpace/minecraft-cyberente). Es gelten dessen Regeln: [rules.md](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/agents/rules.md) und
[conventions.md](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/agents/conventions.md).
Wie alles zusammenhängt, zeigt die [Architektur](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/architecture.md). Hier nur, was Core betrifft.

- **Inhalt:** alles, was mehrere CyberEnte-Plugins brauchen: Bibliotheken (Hibernate, HikariCP, MariaDB-Treiber, exp4j),
  Datenbank, Inventare, Menüs, Texte, Geld, Netzwerk, Updater. Core baut nicht auf CyberEnte und Space auf, lädt sie aber herunter.
- **Anschlüsse** sind die Getter von `CyberEnteCore`. CyberEnte und Space bauen gegen die veröffentlichte Jar: erst Core
  veröffentlichen, dann dort `coreVersion` anheben. Lokal geht `-PcoreJar=<Pfad>`.
- **Dateien** liegen in `plugins/CyberEnte-Core/`; `CoreFolder` holt sie einmal aus `plugins/CyberEnte/`. Schlüssel bleiben im
  Namespace `cyberente`, sonst gehen Inventare verloren.
- **`/cyberente`** gehört Core (`root`), mit `update` und `restart`. Andere Plugins ergänzen Unterbefehle.
- **Datenbank:** `openFor` für Daten dieses Servers, `openShared` für Daten aller Server. Alle teilen sich einen Pool
  (`DatabasePool`, ADR-068), nur Core schließt ihn. Kein Plugin öffnet eigene Verbindungen.
- **Prüfen:** `./gradlew build` und `./gradlew serverTest -PtestDatabase=<host:port>` (leere Datenbank `cyberente`, `root`,
  Passwort `servertest`). Mit `-PtestFolia -PtestServer=26.3` auf Folia; dort fallen Zugriffe aus der falschen Region auf.
