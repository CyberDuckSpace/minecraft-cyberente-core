# Party

Spieler tun sich zusammen. Jeder Server hat seine eigenen Partys; Server, die `party` in derselben Gruppe von
`network.server.sync` haben, teilen sie, dann auch über Server hinweg. Gespeichert wird in der gemeinsamen Datenbank
(`network.database` in `config.json`, leer = die eigene), mit dem Server oder der Gruppe als Schlüssel; die Tabellen von
vorher bleiben als `old_party_*`. Ohne Verbindung zu anderen Servern geht alles auf dem einen Server.

Anfangs aus. Einschalten mit `/core features enable party` (Permission `cyberente.features`) oder `"party": true` in
`config.json`, dann neu starten. Solange sie aus ist, gibt es keine Befehle und keine Tabellen.

## Befehle

Permission für alles: `cyberente.party` (Standard: jeder).

| Befehl | Wer | Wirkung |
|---|---|---|
| `/party` (`/p`) | alle | Menü |
| `/party invite <spieler>` | Leiter, Co-Leiter | lädt ein. Wer in keiner Party ist, gründet damit eine |
| `/party accept [spieler]`, `deny [spieler]` | Eingeladene | nimmt an oder lehnt ab, ohne Namen die neueste Einladung |
| `/party leave` | alle | verlässt die Party |
| `/party kick <mitglied>` | Leiter, Co-Leiter | wirft hinaus, Co-Leiter nur einfache Mitglieder |
| `/party promote`, `demote <mitglied>` | Leiter | macht zum Co-Leiter und zurück |
| `/party transfer <mitglied>` | Leiter | übergibt die Leitung und bleibt Co-Leiter |
| `/party list` | alle | Menü der Mitglieder mit Rolle und Server; ein Klick zeigt, was man mit dem Mitglied tun darf, sonst das Menü der Party |
| `/party chat <text>`, `/pc <text>` | alle | schreibt nur an die Party |
| `/party follow [on\|off]` | alle | beim Serverwechsel des Leiters mitkommen |
| `/party settings [<einstellung> on\|off]` | Leiter, Co-Leiter | Einstellungen |

| Einstellung | Standard | Bedeutung |
|---|---|---|
| `invites` | aus | alle dürfen einladen |
| `missions` | an | alle dürfen Missionen annehmen (CyberEnte-Space) |
| `together` | an | beim Serverwechsel des Leiters kommen die anderen mit |
| `damage` | aus | Mitglieder können einander verletzen, auch mit Pfeilen |
| `passengers` | aus | In Fahrzeugen anderer Mitglieder nur mitfahren, statt sie zu fahren, einzupacken und zu öffnen (CyberEnte-Space ab 2.3.0) |

## Regeln

- Höchstens 8 Spieler, offene Einladungen zählen mit. Eine Einladung gilt 60 Sekunden, auch nach einem Nein kann man so
  lange nicht noch einmal eingeladen werden.
- Geht der Leiter, leitet der dienstälteste Co-Leiter, sonst das dienstälteste Mitglied.
- Wer 30 Minuten auf keinem Server war, ist nicht mehr dabei.
- Ist nur noch einer da und keine Einladung offen, löst sich die Party auf.
- **Serverwechsel:** Mit dem Leiter kommen alle mit, die auf demselben Server sind und folgen, solange auf dem Ziel Platz ist.
  Der Leiter erfährt, wer nicht dabei ist. Mitglieder auf anderen Servern bekommen einen Knopf im Chat. Ein unsichtbarer
  Leiter (`/vanish`) nimmt niemanden mit.
- Unsichtbare Spieler kann man nicht einladen, in der Liste stehen sie als offline. Spieler anderer Server kennt man nur, wenn diese ihre
  Spieler melden (`sharedPlayers`).
- **Datenbank weg:** Die Party bleibt, wie sie zuletzt war, aber nichts lässt sich ändern und `/pc` geht nicht.

## Für andere Plugins

`core.getParties()` ist leer, solange die Party aus ist. Aus jedem Thread:

```java
Optional<Party> party = parties.of(player.getUniqueId()); // aus dem Speicher
party.get().mayAcceptMissions(player.getUniqueId());
parties.addListener(new PartyListener() { … });           // joined, left, dissolved: auf jedem Server
parties.addJoinWarning(player -> Optional.of(text));      // zeigt vor dem Beitritt, was verloren geht
```

`Party` ist eine Momentaufnahme. Die Meldungen kommen auf dem globalen Thread, für Welt und Spieler danach in deren Thread
wechseln. Was passiert, während ein Server aus ist, meldet er nicht nach: beim Betreten mit `of` vergleichen.
