# Gemeinsame Verträge für Entwickler

Was alle Plugins gleich machen: [Menüs](#menüs), [Hilfen in Inventaren](#hilfen-in-inventaren), [Bereiche](#bereiche-in-settings),
[Einstellungen](#einstellungen-eines-spielers), [Schalter](#schalter), [Dateien](#dateien) und [Beenden](#beenden).

## Menüs

Ein Menü wird einmal beschrieben und jedem Spieler so gezeigt, wie er es in `/settings` gewählt hat: als Formular, Inventar oder im Chat. Wer das
Java-Addon hat und nichts gewählt hat, sieht das [Fenster der Mod](#fenster-der-mod).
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
| `MenuEntry` | Ein Knopf: Text, Symbol, Hinweis (`withHint`), „gewählt“ (`withChosen`), „geht gerade nicht“ (`withLocked`) und was der Klick tut |
| `MenuInput`, `MenuAnswers` | Eingaben (Text, Auswahl, Zahl) und was der Spieler eingetragen hat |
| `MenuPlace` | Seite und Suche eines Spielers in einer Liste |
| `OwnWindow` | Inventar mit echten Items, das die Mod [in ihrem Stil](#inventare-im-stil-der-mod) zeichnet |
| `SlotPictures`, `SlotPicture` | i-Symbol und Bilder für leere Plätze in Inventaren mit echten Items |

**Das macht Core von selbst,** das Plugin beschreibt nur seine Knöpfe:

- **Zurück und Schließen** stehen immer unten. `back(…)` zeigt „Zurück“, ohne steht dort „Schließen“.
- **Seiten:** Passt eine Liste nicht (Formular und Mod 40, Inventar 36, Chat 14), wird sie geblättert.
- **Suche:** `searchable()` gibt Listen ab 10 Knöpfen eine Suche in Texten und Hinweisen, `searchable(alle)` sucht in dem, was hinter Gruppen liegt. Namen, die erst das Spiel übersetzt, findet sie nicht.
- **Gewählt:** `entry.withChosen(true)` setzt den grünen Haken, im Inventar leuchtet das Item.
- **Gesperrt:** `entry.withLocked(true)` zeigt ein Schloss, der Klick tut nichts. Warum, gehört in den Hinweis.
- **Reiter:** `tab(…)`, höchstens 7, auf jeder Seite; der offene ist „gewählt“.
- **Hinweise** stehen beim Drüberfahren. Auf Bedrock ist ein kurzer (bis 90 Zeichen, ohne Umbruch) die zweite Zeile des Knopfs. Längere stehen mit dem Namen des
  Knopfs im Text darüber, und wenn das zusammen mehr als etwa neun Zeilen sind, auf einer eigenen Seite hinter dem Knopf „Erklärungen“ (`BedrockHints`).

**Beachten:**

- **Eingaben:** Menüs damit sind immer ein Formular oder das Fenster der Mod. Auf Bedrock sind sie mit mehreren Knöpfen unhandlich, dafür gibt es `page`. Schließen gilt dort als Klick,
  leere Eingaben also abfangen.
- **Schalter:** Mit `staysOpen` bleibt das Fenster beim Klick stehen, bis das nächste kommt. Jeder Klick muss wieder ein Menü zeigen. Auf Bedrock schließt ein
  Formular immer beim Klick, dort kommt das nächste danach.
- **Auf der Seite bleiben:** Wer das Menü nach einem Klick neu zeigt, gibt ihm denselben `MenuPlace` mit. Für Befehle mit Seite: `MenuPlace.onPage(2)`.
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

## Fenster der Mod

Das [Java-Addon](https://github.com/CyberDuckSpace/minecraft-cyberente-java-addon/blob/master/docs/server-menus.md) zeichnet Menüs selbst.
Plugins tun dafür nichts: `Menus` schickt ihm dasselbe Menü als Nachricht (`ModWindows`, `ModMessages`).

- **Wer es sieht:** alle mit der Mod, die nichts anderes gewählt haben. In einem Bereich kann man es auch einzeln wählen (`ModStyle`).
- **Version:** Sie steht im Namen der Kanäle, `cyberente:menu/1` und `cyberente:menu_answer/1`. Passen Mod und Server nicht zusammen, kommt das Formular,
  ebenso wenn ein Menü zu groß ist oder die Mod es nicht lesen kann. Was eine alte Mod übergehen darf, braucht keine neue Version, alles andere schon.
- **Der Server traut der Mod nichts zu:** Eine Antwort nennt nur Menü, Knopf und Eingaben. Sie gilt einmal, nur für das offene Menü dieses Spielers, und
  Eingaben müssen zu den Feldern passen. Rechte prüft das Plugin beim Klick wie immer.
- **Schließen:** Tod, Weltwechsel und Verlassen beenden das Menü. Von selbst schließt es `menus.closeWindow(player)`.
- **Beispiele** für die Nachrichten liegen in `src/test/resources/mod-menu`, gleich in beiden Projekten. Wer sie ändert, ändert beide.

## Besondere Modi anzeigen

Eine Leiste oben zeigt einem Spieler, welcher Modus gerade an ist, zum Beispiel `/vanish`. Nur er sieht sie. Nicht zu verwechseln mit den [Spielmodi](modes.md).

```java
ModeSign sign = core.getAdminModes().add(plugin, new AdminMode(messages.text(NAME), ModeColor.ADMIN));
sign.show(player, true);    // auf dem Thread des Spielers, gern auch mehrmals
sign.show(player, false);
```

- **Mehrere Modi** stehen zusammen in einer Leiste. Rot (`ADMIN`) geht vor Gelb (`BUILDING`).
- **Ende:** Beim Verlassen und wenn das Plugin stoppt, verschwindet sie von selbst. Nach dem Beitritt meldet das Plugin den Modus neu.
- **Java-Addon:** leuchtender Rand in derselben Farbe, über den Kanal der Fenster: `{"type": "mode", "menu": 0, "color": "#FFD740"}`, ohne `color` ist er weg.
  Eine ältere Mod übergeht die Nachricht.

## Befehle zum Anklicken

Steht in einem Text ein Befehl, macht `Messages` ihn anklickbar: Ein Klick schreibt ihn ins Chatfeld, ausgeführt wird nichts. In den Texten ist dafür nichts zu tun.

- **Was zählt:** nur Befehle, die es auf dem Server gibt. Ab dem, was man selbst wählt (`<spieler>`, `[seite]`, `an|aus`), endet der Klick mit einem Leerzeichen.
- **Befehl aus dem Code:** `<command>{0}</command>` im Text. Andere Werte werden nie anklickbar, also auch nicht, was Spieler schreiben.
- **Texte aus anderen Dateien** (Hilfe): `messages.format(zeile)` statt `Message.text(zeile)`.
- **Ganze Zeile mit eigenem Klick:** `TextClicks.whole(text, click)`, sonst gewinnt der Befehl darin.
- **In Fenstern** kann das Spiel nichts ins Chatfeld schreiben. Ein Klick schließt das Fenster, und der Befehl steht anklickbar im Chat. Das Java-Addon öffnet den
  Chat selbst; das zeigt es mit dem Kanal `cyberente:window_commands/1`.
- **Bedrock** kennt keine Klicks im Chat, dort bleibt es beim Lesen.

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

### Inventare im Stil der Mod

Inventare unserer Plugins öffnet man mit `OwnWindow.create(holder, plätze, titel)` statt `Bukkit.createInventory(…)`. Das Java-Addon zeichnet sie dann wie
seine eigenen Fenster, auch Menüs als „Inventar“. Plätze, Klicks und Items bleiben gleich.

- Erkannt werden sie an einer unsichtbaren Marke im Titel (`insertion`, mit Version). Ohne Mod, mit alter Mod und auf Bedrock sieht alles aus wie eine Truhe.
- Graue Glasscheiben ohne Namen oder ohne Tooltip gelten als Füllung, die Mod lässt sie weg.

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
- Menüs nur für manche: `add(plugin, area, player -> player.hasPermission(…))`, die anderen sehen den Bereich nicht. So macht es Core mit `updates`.
- Fertig zu haben: `core.getPeopleMenus()` und `core.getTravelMenus()`.
- `ExtraStyle` ist eine Art, die nur dieser Bereich hat. Was sie tut, macht das Plugin und fragt `area.styleOf(player)`.
- Was überall gilt, kommt mit `core.getPlayerSettings().add(…)` auf die erste Seite.

## Einstellungen eines Spielers

Alles, was ein Spieler für sich wählt, speichert `preferences/`: ein Weg für alle Plugins, gültig auf allen Servern der gemeinsamen Datenbank
(Tabelle `player_settings`). Bis er wählt, ist es **nicht eingestellt** und der Standard gilt.

```java
static final Setting<Boolean> SIDEBAR = Setting.flag("sidebar", true)
        .takenFrom(player -> player.getPersistentDataContainer().has(HIDDEN) ? Optional.of(false) : Optional.empty());

// onEnable
core.getSettingStore().add(SIDEBAR, player -> sidebars.update(player));
PlayerSettings settings = core.getPlayerSettings();
settings.add(settings.onOff(messages.text(TITLE), Material.OAK_SIGN, SIDEBAR)
        .onlyFor(player -> player.hasPermission(PERMISSION)));

// überall, im Thread des Spielers
if (SIDEBAR.of(player)) …                                      // was gilt
SIDEBAR.chosen(player)                                         // leer = nicht eingestellt
core.getSettingStore().choose(player, SIDEBAR, false);         // oder reset(player, SIDEBAR)
```

- **Arten:** `flag`, `oneOf` (Enum), `text`, sonst `of` mit eigener Umwandlung in Text. Für mehrere Werte gibt es `settings.choice(…)`.
- **Alte Werte:** `takenFrom` liest, wo das Plugin bisher gespeichert hat. Sie werden einmal übernommen; haben zwei Server verschiedene, gilt der, auf dem der Spieler
  zuerst beitritt.
- **Ohne Datenbank** geht alles weiter: Der Spieler trägt eine Kopie bei sich. Was er dann wählt, kommt in die Datenbank, sobald sie wieder da ist. Es gilt immer
  die neueste Wahl, die Uhren der Server müssen also ungefähr stimmen.
- Kurz nach dem Beitritt kann eine Wahl vom anderen Server eintreffen, dafür ist der zweite Wert von `add`.

## Schalter

Was ein Admin an- und ausschaltet, beschreibt ein Enum mit `features/Switch`. Alle Plugins teilen sich ein Fenster: Reiter je Plugin, Gruppen ab 12 Schaltern,
Zustand und Hinweise („wirkt nach Neustart“, „braucht erst space_station“), Suche.

```java
enum Feature implements Switch<Feature> { … }             // id, messageKey, groupKey, parent, needsRestart

Switches<Feature> features = new Switches<>(Feature.class, config);   // config: SwitchStore<Feature>
SwitchCommands<Feature> part =
        core.getSwitchBoard().add(space, PERMISSION, "/space features", features, messages);
RootCommand root = new RootCommand("space", List.of(), PERMISSION, beschreibung, space.name(), messages)
        .add(new FeaturesSubcommand(part, messages))
        .add(new VersionSubcommand("space", PERMISSION, messages));

if (features.isOn(Feature.SPACE_STATION)) …                       // wirkt sofort, überall fragen
features.onChange(Feature.SPACE_STATION, on -> …);                // auf- und abbauen
```

- `add` in `onEnable`, das Plugin bekommt den Teil seines Befehls zurück. Ohne Wörter öffnet er das Fenster, die Konsole bekommt eine Liste.
- **Hauptbefehle** baut `root/RootCommand`: `/core`, `/cyberente` und `/space` haben alle `features` und `version`, eigene Teile sind ein `RootPart`.
- **Gruppen** sind Textschlüssel. Core hat `features.group.people`, `.travel`, `.economy` und `.admin`, eigene stehen in den Texten des Plugins.
- **`needsRestart`:** `isOn` bleibt bis zum Neustart, wie es beim Start war. Alle Schalter von Core außer `bedrockForms` sind so.
- `SwitchedCommand` und `SwitchedRecipe` sind Befehle und Rezepte, die es nur mit ihrer Funktion gibt.
- Die Texte `messages` müssen die von Core hinter sich haben (`new Messages(…, core.getMessages())`).

## Dateien

Einzelne Einstellungen gehören in die `config.json` (`BoundedConfig`). Eigene Dateien gibt es nur für lange Listen, ihre Vorlage liegt in `storage/` im Jar:

```java
JsonPart file = new TemplateFile(ShopConfig.class, "shop.json", logger).load(dataFolder);
int hours = file.part("offers").number("hours", 1, 240);
List<Offer> offers = file.list("items", entry -> new Offer(
        entry.text("item", ITEM.asMatchPredicate(), "is no item"),
        entry.has("amount") ? entry.number("amount", 1, 64) : 1));
```

- **Eine Regel für falsche Werte:** Fehlt etwas, gilt die Vorlage. Ist etwas falsch, gilt sie auch, und das Log nennt Datei und Stelle, nie den Wert. Ein
  falscher Eintrag einer Liste fällt weg, die anderen bleiben.
- Die Datei des Admins wird deshalb nie überschrieben. Neues aus der Vorlage ergänzt `load(folder, (own, template) -> …)`.

## Beenden

`utils/Shutdown` beendet die Teile eines Plugins in umgekehrter Reihenfolge. Ein Fehler überspringt nicht den Rest, was nie gestartet ist, wird nicht gefragt.

```java
this.shutdown = new Shutdown(getLogger());        // onEnable, zuerst
this.missions.start();
this.shutdown.add("missions", this.missions::close);

this.shutdown.now("tasks", this.scheduler::shutdown);   // onDisable: zuerst die Aufgaben
this.shutdown.run();
```
