![CyberEnte Core](images/banner.png)

> CyberEnte Core – Paper-Plugin für Minecraft: Gemeinsamer Unterbau aller CyberEnte-Plugins. Für den CyberEnte-Server.

[![Release](https://img.shields.io/github/v/release/CyberDuckSpace/minecraft-cyberente-core?label=Release&style=for-the-badge)](https://github.com/CyberDuckSpace/minecraft-cyberente-core/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/CyberDuckSpace/minecraft-cyberente-core/ci.yaml?branch=master&label=Build&style=for-the-badge)](https://github.com/CyberDuckSpace/minecraft-cyberente-core/actions)
[![Lizenz](https://img.shields.io/github/license/CyberDuckSpace/minecraft-cyberente-core?label=Lizenz&style=for-the-badge)](LICENSE)

## 📥 Installation

Nur [`CyberEnte-Core-paper.jar`](https://github.com/CyberDuckSpace/minecraft-cyberente-core/releases/latest) in den
`plugins`-Ordner legen und den Server starten. Core lädt [CyberEnte](https://github.com/CyberDuckSpace/minecraft-cyberente) und
[Space](https://github.com/CyberDuckSpace/minecraft-cyberente-space) herunter, nach einem Neustart sind sie aktiv. Updates und
Neustart: `/update` und `/cyberente restart`.

Core ersetzt CyberEnte-Extended. Die alte Jar kann danach weg.

## 📚 Mehr

[Geld](docs/money.md) · [Spielmodi](docs/modes.md) · [Server verbinden](docs/network.md) · [Party](docs/party.md) · [NPCs](docs/npc.md) · [Kamerafahrten](docs/camera.md) · [Namen](docs/names.md) · [Whitelist](docs/whitelist.md) · [Formulare auf Bedrock](docs/bedrock.md) · [Menüs und gemeinsame Verträge](docs/menus.md) · [Konfiguration](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/configuration.md) ·
[Wie alles zusammenhängt](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/architecture.md)

## 🧪 Selbst bauen

Mit JDK 25:

```bash
./gradlew build        # build/libs/CyberEnte-Core-paper.jar
./gradlew runServer    # Testserver zum Ausprobieren
./gradlew serverTest   # automatische Tests auf einem echten Server
```

## 👥 Autoren

🐤 [@CyberEnte](https://www.github.com/cyberente) · 🍪 [@KeksGauner](https://www.github.com/keksgauner)
