# CyberEnte-Core – Hinweise für KI-Agenten

Core ist Submodul von [minecraft-cyberente](https://github.com/keksgauner/minecraft-cyberente). Es gelten dessen Regeln: [rules.md](https://github.com/keksgauner/minecraft-cyberente/blob/master/docs/agents/rules.md) und
[conventions.md](https://github.com/keksgauner/minecraft-cyberente/blob/master/docs/agents/conventions.md).
Wie alles zusammenhängt, zeigt die [Architektur](https://github.com/keksgauner/minecraft-cyberente/blob/master/docs/architecture.md). Hier nur, was Core betrifft.

- **Inhalt:** alles, was mehrere CyberEnte-Plugins brauchen: Bibliotheken (Hibernate, HikariCP, MariaDB-Treiber, exp4j),
  Datenbank, Inventare, Menüs, Texte, Updater. Core kennt CyberEnte und Space nicht.
- **Anschlüsse** sind die Getter von `CyberEnteCore`. CyberEnte und Space bauen gegen die veröffentlichte Jar: erst Core
  veröffentlichen, dann dort `coreVersion` anheben. Lokal geht `-PcoreJar=<Pfad>`.
- **Daten bleiben, wo sie waren:** Ordner `plugins/CyberEnte/`, Schlüssel im Namespace `cyberente`. Sonst gehen Inventare
  verloren.
- **Datenbank:** `openFor` für Daten dieses Servers, `openShared` für Daten aller Server.
- **Prüfen:** `./gradlew build` und `./gradlew serverTest -PtestDatabase=<host:port>` (leere Datenbank `cyberente`, `root`,
  Passwort `servertest`).
