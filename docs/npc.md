# NPCs

Figuren, die beim Klick etwas tun. Sie bleiben nach einem Neustart stehen, sind unverwundbar, sehen Spieler in der Nähe an und gehen an
ihren Platz zurück, wenn ein Kolben sie schiebt.

`/npc` ist anfangs aus. Einschalten mit `/core features enable npc` oder `"npc": true` in `config.json`, dann neu starten. NPCs für
Bank und Server, die schon stehen, gehen auch ohne. Die mit einem Befehl machen Pause.

## Befehle

| Befehl | Wirkung |
|---|---|
| `/npc create <art> [ziel]` | stellt an deinem Platz einen NPC auf, mit deiner Blickrichtung |
| `/npc set <art> [ziel]` | gibt dem NPC, den du ansiehst, eine andere Aufgabe. Name und Aussehen bleiben |
| `/npc name [text]` | gibt ihm einen Namen, auch mit Farben wie `<gold>` oder `<gradient:#00e5ff:#69f0ae>`. Ohne Text heißt er wieder wie üblich |
| `/npc skin <aussehen>` | `alex`, `ari`, `efe`, `kai`, `makena`, `noor`, `steve`, `sunny`, `zuri` oder `default` für das übliche |
| `/npc list`, `/npc` | alle NPCs mit Nummer, Aufgabe und Ort. Ein Klick bringt dich hin |
| `/npc tp <nummer>` | dasselbe zum Tippen |
| `/npc remove` | entfernt den NPC, den du ansiehst (bis 8 Blöcke), sonst den nächsten, auf den du in 30 Sekunden rechts klickst |
| `/npc remove <nummer>` | entfernt ihn von überall, wenn sein Chunk geladen ist oder er nicht mehr da steht |

Die Konsole kann nur `list` und `remove <nummer>`.

| Art | Klick |
|---|---|
| `server <name>` | wechselt zu diesem [Server](network.md) |
| `bank` | öffnet die [Bank](money.md#bank) |
| `warp <name>` | bringt zu diesem Warp, aus CyberEnte |
| `shop` | öffnet den Shop, aus CyberEnte-Space |
| `command <befehl>` | führt den Befehl mit den Rechten dessen aus, der klickt |
| `command admin <befehl>` | die Konsole führt ihn aus |

`{player}` im Befehl wird zum Namen dessen, der klickt. Einen Befehl, der selbst `admin` heißt, schreibt man mit Schrägstrich:
`/npc create command /admin`. Klicken darf jeder, höchstens einmal pro Sekunde.

## Sicherheit

| Permission | Standard | Erlaubt |
|---|---|---|
| `cyberente.npc` | OP | `/npc` |
| `cyberente.npc.admin` | OP | zusätzlich `command admin` |

- **`cyberente.npc` nur an Vertraute:** Ein Befehl läuft mit den Rechten dessen, der klickt, also auch mit denen eines OPs.
- Namen mit anderen Zeichen als Buchstaben, Ziffern und `_` (Bedrock auch mit `.` davor) setzt `{player}` nicht ein, der Befehl läuft dann
  nicht. So kann sich auf Servern ohne Anmeldung niemand `@a` nennen.
- Was ein NPC tut, steht nur in `npcs.json`, nicht an der Figur. Eine nachgebaute Figur hat deshalb keinen Befehl.
- Jeder Befehl der Konsole steht mit dem Namen des Spielers im Log.

## Datei

`plugins/CyberEnte-Core/npcs.json` kennt alle NPCs, auch in Chunks, die nicht geladen sind. Sie gehört ins Backup: Ohne sie sind die NPCs
noch da, aber ohne Aufgabe, bis ein Admin sie mit `/npc set` neu vergibt. Nur bei NPCs aus `/server npc` und `/bank npc` (Core bis 3.1.6) steht
die Aufgabe noch an der Figur. Sie kommen in die Liste, sobald ihr Chunk das erste Mal geladen wird.

Verschwindet ein NPC, zum Beispiel durch `/kill`, verschwindet er auch aus der Liste. Fehlt er beim Laden seines Chunks oder ist seine Welt
nicht geladen, zeigt die Liste das mit `[entfernen]`.

## Eigene Arten

Andere Plugins melden Arten in `onEnable` an. Fehlt das Plugin, bleibt der NPC stehen und sagt beim Klick, dass er nichts zu tun hat.

```java
core.getNpcs().register(new NpcKind() {
    @Override public String id() { return "warp"; }                  // nie ändern
    @Override public boolean needsTarget() { return true; }
    @Override public List<String> targets() { return warps.names(); } // Vorschläge, etwas anderes geht nicht
    @Override public NpcLook look(String warp) {
        return new NpcLook(messages.text("warp.npc", warp), messages.text("warp.npc.hint"), Color.AQUA);
    }
    @Override public void click(Player player, String warp) { travel.start(player, warp); }
});
```

Freiwillig sind `greeting` (Gruß an Spieler in der Nähe), `findTarget` (Ziele, die nicht in der Liste stehen) und `permission` (was man zum
Aufstellen zusätzlich braucht). `click` läuft im Thread des Spielers, alles andere wird immer wieder aus beliebigen Threads gefragt.

Hat ein Plugin schon NPCs aus der Zeit vor `/npc` aufgestellt, übergibt es sie mit `adopt`, dann stehen sie in der Liste. Zeigt es an ihrer Stelle
manchen Spielern eine andere Figur, meldet es sie mit `standIn`: Klicks und `/npc` meinen dann den NPC. `lookOf` sagt, wie er gerade aussehen soll,
`kindOf`, was ein NPC gerade tut, auch einer von Core (`Npcs.BANK_KIND`).
