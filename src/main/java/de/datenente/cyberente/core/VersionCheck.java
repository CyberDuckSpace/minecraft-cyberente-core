/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.core;

import de.datenente.cyberente.updater.Version;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;

/**
 * Says in the log which of our plugins is too old for another one. It only warns, all of them start anyway. Each plugin has
 * a {@link #FILE} in its jar; those from before it have none and are only compared with what the others need.
 */
final class VersionCheck {

    /** Names of plugins with the oldest version that works. CyberEnte and Space know this name, too. */
    static final String FILE = "cyberente-versions.properties";

    private final Logger logger;

    VersionCheck(Logger logger) {
        this.logger = logger;
    }

    /** @param needs the oldest versions of other plugins by their names */
    record Installed(String name, String version, Map<String, String> needs) {}

    /** Before anything is started: what does not fit can fail at once. */
    void warn(Plugin[] plugins) {
        problems(Arrays.stream(plugins).map(this::read).toList()).forEach(this.logger::warning);
    }

    /** One line for each plugin that is older than another one needs. */
    static List<String> problems(List<Installed> plugins) {
        Map<String, Installed> byName = new HashMap<>();
        plugins.forEach(plugin -> byName.put(plugin.name(), plugin));
        List<String> problems = new ArrayList<>();
        for (Installed plugin : plugins) {
            plugin.needs().forEach((name, oldest) -> {
                Installed other = byName.get(name);
                if (other == null || !isOlder(other.version(), oldest)) return;
                problems.add(other.name() + " " + other.version() + " is too old: " + plugin.name() + " "
                        + plugin.version() + " needs " + other.name() + " " + oldest
                        + " or newer. Starting anyway, errors can follow until it is updated.");
            });
        }
        return problems;
    }

    /** Versions that cannot be read are not compared. */
    private static boolean isOlder(String version, String oldest) {
        Optional<Version> needed = Version.parse(oldest);
        return needed.isPresent()
                && Version.parse(version).filter(needed.get()::isNewerThan).isPresent();
    }

    private Installed read(Plugin plugin) {
        Map<String, String> needs = new HashMap<>();
        try (InputStream file = plugin.getResource(FILE)) {
            Properties content = new Properties();
            if (file != null) content.load(file);
            content.stringPropertyNames().forEach(name -> needs.put(name, content.getProperty(name)));
        } catch (IOException | IllegalArgumentException ex) {
            this.logger.log(Level.WARNING, "Could not read " + FILE + " of " + plugin.getName(), ex);
        }
        return new Installed(plugin.getName(), plugin.getPluginMeta().getVersion(), needs);
    }
}
