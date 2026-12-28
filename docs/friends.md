# Freunde

Wer mit wem befreundet ist, gilt auf allen Servern. Gespeichert wird in der gemeinsamen Datenbank (`network.database` in
`config.json`, leer = die eigene), in den Tabellen `friend_…`. Ohne Verbindung zu anderen Servern geht alles auf dem einen Server.

Anfangs aus. Einschalten mit `/cyberente enable friends` (Permission `cyberente.features`) oder `"friends": {"enabled": true}` in
`config.json`, auf jedem Server, dann neu starten. Solange es aus ist, gibt es keine Befehle und keine Tabellen.

## Befehle

Permission für alles: `cyberente.friends` (Standard: jeder).

| Befehl | Wirkung |
|---|---|
| `/friend` (`/friends`) | Menü |
| `/friend add <spieler>` | schickt eine Anfrage, auch an Spieler, die offline oder auf einem anderen Server sind. Hat der andere schon gefragt, seid ihr gleich Freunde |
| `/friend accept [spieler]`, `deny [spieler]` | nimmt an oder lehnt ab, ohne Namen die neueste Anfrage |
| `/friend cancel <spieler>` | zieht die eigene Anfrage zurück |
| `/friend remove <spieler>` | beendet die Freundschaft, der andere bekommt keine Meldung |
| `/friend list [seite]` | Freunde mit Server, wer online ist zuerst |
| `/friend requests [seite]` | offene Anfragen in beide Richtungen |
| `/friend jump <spieler>` | wechselt auf den Server des Freundes, auch ohne `cyberente.server`. Zum Spieler selbst geht es mit `/tpa` |
| `/friend toggle [<einstellung>]` | schaltet eine Einstellung um, ohne Namen kommt `/settings` |

Jeder stellt für sich ein, in `/settings` oder mit `toggle`. Es gilt auf allen Servern, anfangs ist alles an.

| Einstellung | Bedeutung, wenn sie an ist |
|---|---|
| `requests` | andere können Anfragen schicken |
| `jump` | Freunde können auf den Server nachspringen |
| `online` | Freunde sehen, ob und wo man online ist |
| `notify` | Meldungen im Chat: Freund online oder offline, neue Anfrage, Anfrage angenommen |

## Regeln

- Höchstens 100 Freunde und 30 eigene offene Anfragen. Eine Anfrage verfällt nach 30 Tagen. Nach einem Nein kann man erst nach einem
  Tag wieder fragen, nach dem Zurückziehen nach einer Minute.
- Anfragen, die kamen, während man weg war, stehen beim nächsten Betreten im Chat.
- **Online und offline:** Wer den Server wechselt oder nach höchstens 20 Sekunden wiederkommt, löst keine Meldung aus. „Offline“ kommt
  deshalb 20 Sekunden später. Stoppt der ganze Server, gibt es keine Meldung.
- **Unsichtbar (`/vanish`):** zählt überall als offline und sieht genauso aus wie wirklich offline oder ein verborgener Online-Status. Ein- und
  Ausschalten bleibt still. Wer unsichtbar selbst eine Anfrage schickt oder annimmt, verrät sich damit: Der andere bekommt sie sofort.
- Spieler anderer Server sieht man nur, wenn diese ihre Spieler melden (`playerList`).
- **Datenbank weg:** Nichts geht verloren, aber bis sie wieder da ist, antwortet `/friend` nur mit einem Hinweis.

## Für andere Plugins

`core.getFriends()` ist leer, solange die Funktion aus ist. Aus jedem Thread:

```java
friends.areFriends(one.getUniqueId(), other.getUniqueId()); // aus dem Speicher
List<Person> all = friends.of(player.getUniqueId());        // nach Namen, auch wer offline ist
friends.addListener(new FriendListener() { … });            // added, removed: auf jedem Server
```

Die Meldungen kommen auf dem globalen Thread. Was passiert, während ein Server aus ist, meldet er nicht nach. Wer anzeigt, ob ein Freund
online ist, muss selbst auf unsichtbare Spieler achten (`core.getNetwork().isHidden(player)`).
