# Menüs für Entwickler

Ein Menü wird einmal beschrieben und jedem Spieler so gezeigt, wie er es in `/settings` gewählt hat: als Formular, Inventar oder im Chat.
CyberEnte, Core, Space und andere Plugins benutzen nur diese API und bauen keine eigenen Fenster. Alles liegt in `menu/`.

```java
menus.show(player, Menu.list(messages.text(TITLE))
        .text(messages.text(PRICES))
        .button(MenuEntry.of(messages.text(BUY), Material.EMERALD, this::buy))
        .back(this::openMainMenu)
        .build());
```

| Klasse | Aufgabe |
|---|---|
| `Menus` | Zeigt ein Menü. Eigene Texte: `new Menus(scheduler, messages)` |
| `Menu` | Was drin ist: `list` (Knöpfe), `page` (Text oder Eingabe mit einem Knopf), `text` (langer Text), `question` (Ja und Nein) |
| `MenuEntry` | Ein Knopf: Text, Symbol, Hinweis (`withHint`), „gewählt“ (`withChosen`) und was der Klick tut |
| `MenuInput`, `MenuAnswers` | Eingaben (Text, Auswahl, Zahl) und was der Spieler eingetragen hat |
| `MenuPlace` | Seite und Suche eines Spielers in einer Liste |
| `SlotPictures`, `SlotPicture` | i-Symbol und Bilder für leere Plätze in Inventaren mit echten Items |

**Das macht Core von selbst,** das Plugin beschreibt nur seine Knöpfe:

- **Zurück und Schließen** stehen immer unten. `back(…)` zeigt „Zurück“, ohne steht dort „Schließen“.
- **Seiten:** Passt eine Liste nicht (Formular 40, Inventar 36, Chat 14), wird sie geblättert.
- **Suche:** `searchable()` gibt Listen ab 10 Knöpfen eine Suche in Texten und Hinweisen. Namen, die erst das Spiel übersetzt, findet sie nicht.
- **Gewählt:** `entry.withChosen(true)` setzt den grünen Haken, im Inventar leuchtet das Item.
- **Reiter:** `tab(…)`, höchstens 7, auf jeder Seite; der offene ist „gewählt“.
- **Hinweise** stehen beim Drüberfahren. Auf Bedrock ist ein kurzer (bis 60 Zeichen) die zweite Zeile des Knopfs.

**Beachten:**

- **Eingaben:** Menüs damit sind immer ein Formular. Auf Bedrock sind sie mit mehreren Knöpfen unhandlich, dafür gibt es `page`. Schließen gilt dort als Klick,
  leere Eingaben also abfangen.
- **Schalter:** Mit `staysOpen` bleibt das Fenster beim Klick stehen, bis das nächste kommt. Jeder Klick muss wieder ein Menü zeigen.
- **Auf der Seite bleiben:** Wer das Menü nach einem Klick neu zeigt, gibt ihm denselben `MenuPlace` mit.
- **Klicks** laufen im Thread des Spielers und gelten einmal, 10 Minuten lang. Im Chat stehen die anderen Knöpfe danach noch da: Rechte beim Klick prüfen.

```java
void open(Player player, MenuPlace place) {
    Menu.Builder menu = Menu.list(messages.text(TITLE)).searchable().staysOpen().place(place);
    for (Lamp lamp : lamps) {
        menu.button(MenuEntry.of(lamp.name(), Material.LANTERN, clicker -> {
                    lamp.toggle();
                    open(clicker, place);
                })
                .withChosen(lamp.isOn()));
    }
    menus.show(player, menu.build());
}
```

## Hilfen in Inventaren

Für Inventare mit echten Items, die ein Spieler für sich offen hat. Niemand kann die Bilder herausnehmen; beim Hineinlegen machen sie Platz, danach kommen sie wieder.

```java
core.getSlotPictures().open(player, inventory, List.of(
        new SlotPicture.Info(8, messages.text(TITLE), List.of(messages.text(WHAT_FOR))),
        new SlotPicture.Wanted(13, messages.text(HELMET), List.of(MenuIcon.of(Material.IRON_HELMET)))));
```

- `Wanted` nur für Plätze, die etwas Bestimmtes erwarten, nicht im Lager. Mehrere Bilder wechseln sich ab. Blass sind sie nur mit einem blassen Bild aus dem
  Resource-Pack, das Spiel selbst kann Items nicht durchsichtig zeigen.
- Eigene Listener für Klicks und Schließen sehen nur echte Items, außer bei `EventPriority.LOWEST`. Sonst vorher `SlotPictures.isPicture(item)` fragen.

## Bereiche in `/settings`

Die erste Seite von `/settings` hat, was überall gilt. Dahinter stehen die Bereiche, nach Plugins getrennt: Jeder Bereich zeigt seine Menüs wie der Standard, bis
der Spieler etwas Eigenes wählt.

```java
PluginTab space = new PluginTab("space", messages.text(NAME), MenuIcon.of(Material.ENDER_EYE));
MenuArea vehicles = core.getMenuAreas().add(space, new MenuArea("vehicles", messages.text(TITLE), icon,
        new ExtraStyle("bar", messages.text(BAR), barIcon)));
core.getMenuAreas().addSetting(vehicles, keys);   // eine PlayerSetting, die nur hier gilt
Menus menus = core.getMenus().in(vehicles);       // zeigt Menüs in der Art dieses Bereichs
```

- Anmelden in `onEnable`, einmal je Bereich. Die id steht beim Spieler und ändert sich nie.
- **Gemeinsame Bereiche** meldet man mit `share(…)` an, wer zuerst kommt, gibt Name und Bild: `people` (Party und Freunde), `trade` (Shop und Handel),
  `travel` (Reiseziele).
- `ExtraStyle` ist eine Art, die nur dieser Bereich hat. Was sie tut, macht das Plugin und fragt `area.styleOf(player)`.
- Was überall gilt, kommt mit `core.getPlayerSettings().add(…)` auf die erste Seite.

## Alte Menüs

`MenuDialogs` beschreibt Menüs mit den Teilen eines Formulars von Paper. Es ist abgelöst und bleibt nur, bis CyberEnte und Space umgestellt sind.
