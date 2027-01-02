# Kamerafahrten

Ein Spieler sieht der Welt aus einer Kamera zu, die auf einer weichen Kurve fliegt. Ohne Mod, niemand sonst sieht sie. Mit Schleichen
kommt er heraus. Danach ist er wieder, wo er war, und spielt wie vorher, auch nach Verlassen, Tod, Absturz oder Neustart.

Admins bauen Fahrten mit `/camera` aus CyberEnte ([Befehle](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/commands.md)). Auf Bedrock gibt es keine:
Niemand weiß, ob die Kamera dort ruhig fliegt.

## Für andere Plugins

`core.getCameraFlights()`, im Thread des Spielers:

```java
CameraPath path = new CameraPath(List.of(
        CameraFrame.looking(0, far, house),                   // Ort und wohin sie schaut
        CameraFrame.looking(60, near, house).withPause(20))); // 60 Ticks dorthin, dann 20 Ticks Halt
if (flights.problem(player).isEmpty()) {
    CameraFlight flight = flights.start(player, FlightPlan.of(world, path)
            .landingAt(place)                                 // sonst dort, wo er vorher war
            .ending(end -> goOn(player, end)));
    flight.cancel();                                          // aus jedem Thread
}
```

- **Kurve:** In jedem Punkt ist die Kamera genau zu ihrer Zeit, Tempo und Drehung springen nie. An Start, Ende und Halt steht sie.
- **`problem`** nennt den Grund, wenn es nicht geht: `BEDROCK`, `BUSY` (fliegt schon) oder `DEAD`. Was er dann sieht, entscheidet das Plugin.
- **`ending`** kommt genau einmal, mit dem Grund (`FlightEnd`). Außer bei `DIED` und `QUIT` ist er da schon zurück. Wen jemand in eine andere Welt
  holt (`TAKEN_AWAY`), der bleibt dort.
- **`homeAt`:** wohin er nach Verlassen oder Absturz kommt, wenn das nicht der Ort vor der Fahrt ist.
- **`departing`:** wie er zum Start kommt, zum Beispiel `travelFade::depart` von CyberEnte. **`moving`** meldet jeden Schritt, im Thread der Kamera.
- **`flights.saved()`:** die Fahrten mit Namen, aus jedem Thread. `saved().find(name).flatMap(SavedFlight::path)` gibt die Kurve.

## Datei

`plugins/CyberEnte-Core/camera-flights.json`, am einfachsten mit `/camera` ändern. Zeiten in Ticks (20 sind eine Sekunde), `pitch` von -90 (oben) bis 90.
Eine Fahrt mit Fehler steht im Log und bleibt in der Datei, die anderen gehen trotzdem.
