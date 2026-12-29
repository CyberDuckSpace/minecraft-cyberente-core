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
package de.datenente.cyberente.updater.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.menu.TextPage;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.updater.EntrySettings;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.updater.server.ServerCommands;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;

class UpdateCommandTest {

    static CommandSender sender(boolean manage) {
        CommandSender sender = mock(CommandSender.class);
        when(sender.hasPermission(Updater.PERMISSION)).thenReturn(true);
        when(sender.hasPermission(UpdaterModule.MANAGE_PERMISSION)).thenReturn(manage);
        return sender;
    }

    static UpdateCommand command(UpdaterModule module, Messages messages) {
        when(messages.raw(any())).thenReturn("");
        return new UpdateCommand(module, messages, mock(TextPage.class), mock(BedrockPlayers.class));
    }

    static UpdaterModule module() {
        UpdaterModule module = mock(UpdaterModule.class);
        Updater updater = mock(Updater.class);
        when(module.updater()).thenReturn(updater);
        when(module.entryKeys()).thenReturn(List.of("viaversion", "resourcepack"));
        when(module.installMissingKeys()).thenReturn(List.of("viaversion"));
        return module;
    }

    @Test
    void withoutArgumentTheStatusAndWithHelpTheSubcommands() {
        UpdaterModule module = module();
        Messages messages = mock(Messages.class);
        UpdateCommand command = command(module, messages);
        CommandSender admin = sender(true);
        when(admin.hasPermission(ServerRestart.PERMISSION)).thenReturn(true);

        command.execute(admin, "update", new String[0]);
        verify(module.updater()).status(admin);
        verify(messages, never()).text("updater.help.header");
        command.execute(admin, "update", new String[] {"Help"});
        verify(module.updater(), never()).check(any());
        verify(messages).text("updater.help.header");
        verify(messages).send(admin, "updater.help.all");
        // the updater is off (no targets): says so instead of an empty list
        verify(messages).send(admin, "updater.help.without-targets");
        verify(messages).send(admin, "updater.help.switches", "viaversion, resourcepack", "viaversion");
        verify(messages).send(admin, "updater.help.restart-now");

        command.execute(admin, "update", new String[] {"check"});
        verify(module.updater()).check(admin);
        command.execute(admin, "update", new String[] {"nope"});
        command.execute(admin, "update", new String[] {"check", "now"});
        verify(messages, times(2)).send(admin, "updater.help.wrong");
        verify(module.updater()).check(admin);
    }

    @Test
    void listTakesAnOptionalPage() {
        UpdaterModule module = module();
        Messages messages = mock(Messages.class);
        UpdateCommand command = command(module, messages);
        CommandSender op = sender(false);

        command.execute(op, "update", new String[] {"list"});
        verify(module.updater()).list(op, 1);
        command.execute(op, "update", new String[] {"List", "3"});
        verify(module.updater()).list(op, 3);
        // no number, zero or too many words: the help
        command.execute(op, "update", new String[] {"list", "two"});
        command.execute(op, "update", new String[] {"list", "0"});
        command.execute(op, "update", new String[] {"list", "1", "2"});
        verify(module.updater(), times(2)).list(any(), anyInt());
        verify(messages, times(3)).send(op, "updater.help.wrong");
    }

    @Test
    void helpShowsOnlyWhatTheSenderMayUse() {
        UpdaterModule module = module();
        when(module.updater().targetKeys()).thenReturn(List.of("viaversion", "resourcepack"));
        Messages messages = mock(Messages.class);
        UpdateCommand command = command(module, messages);
        CommandSender op = sender(false);

        command.execute(op, "update", new String[] {"help"});
        verify(messages).send(op, "updater.help.targets", "viaversion, resourcepack");
        verify(messages, never()).send(op, "updater.help.switches", "viaversion, resourcepack", "viaversion");
        verify(messages, never()).send(op, "updater.help.restart-now");
    }

    @Test
    void installMissingIsSwitchedPerPlugin() {
        UpdaterModule module = module();
        UpdateCommand command = command(module, mock(Messages.class));
        CommandSender admin = sender(true);
        command.execute(admin, "update", new String[] {"installmissing", "ViaRewind", "on"});
        verify(module).setInstallMissing(admin, "ViaRewind", true);
        command.execute(admin, "update", new String[] {"InstallMissing", "all", "off"});
        verify(module).setInstallMissing(admin, "all", false);
        // incomplete, wrong value or without the manage permission: nothing changes
        command.execute(admin, "update", new String[] {"installmissing", "viarewind"});
        command.execute(admin, "update", new String[] {"installmissing", "viarewind", "yes"});
        command.execute(sender(false), "update", new String[] {"installmissing", "viarewind", "on"});
        verify(module, times(2)).setInstallMissing(any(), anyString(), anyBoolean());
        assertEquals(List.of("viaversion", "all"), command.nodes.installMissingChoices());
    }

    @Test
    void switchesAreParsed() {
        UpdaterModule module = module();
        UpdateCommand command = command(module, mock(Messages.class));
        CommandSender admin = sender(true);

        command.execute(admin, "update", new String[] {"enable"});
        verify(module).setEnabled(admin, true);
        command.execute(admin, "update", new String[] {"notify", "ViaVersion", "off"});
        verify(module).setEntry(admin, "ViaVersion", UpdaterConfig.Setting.NOTIFY, false);
        command.execute(admin, "update", new String[] {"majorupdates", "all", "off"});
        verify(module).setEntry(admin, "all", UpdaterConfig.Setting.MAJOR_UPDATES, false);
        command.execute(admin, "update", new String[] {"autoupdate", "all", "on"});
        verify(module).setEntry(admin, "all", UpdaterConfig.Setting.AUTO_UPDATE, true);
        command.execute(admin, "update", new String[] {"prereleases", "resourcepack", "none"});
        verify(module).setPreReleases(admin, "resourcepack", PreReleases.NONE);
        command.execute(admin, "update", new String[] {"prereleases", "all", "beta,RC", "snapshot"});
        verify(module)
                .setPreReleases(
                        admin,
                        "all",
                        PreReleases.of(PreReleases.Kind.BETA, PreReleases.Kind.RC, PreReleases.Kind.SNAPSHOT));
        command.execute(admin, "update", new String[] {"autorestart", "empty", "on"});
        verify(module).setAutoRestart(admin, UpdaterConfig.RestartSwitch.EMPTY_SERVER, true);
        command.execute(admin, "update", new String[] {"autorestart", "Countdown", "off"});
        verify(module).setAutoRestart(admin, UpdaterConfig.RestartSwitch.COUNTDOWN, false);
    }

    @Test
    void brokenOrForbiddenChangesDoNothing() {
        UpdaterModule module = module();
        UpdateCommand command = command(module, mock(Messages.class));
        CommandSender admin = sender(true);
        command.execute(admin, "update", new String[] {"disable", "viaversion"});
        command.execute(admin, "update", new String[] {"notify", "viaversion"});
        command.execute(admin, "update", new String[] {"autoupdate", "viaversion", "maybe"});
        command.execute(admin, "update", new String[] {"autorestart"});
        command.execute(admin, "update", new String[] {"autorestart", "on"});
        command.execute(admin, "update", new String[] {"autorestart", "later", "on"});
        command.execute(admin, "update", new String[] {"prereleases", "viaversion"});
        command.execute(admin, "update", new String[] {"prereleases", "viaversion", "nightly"});
        CommandSender op = sender(false);
        command.execute(op, "update", new String[] {"enable"});
        command.execute(op, "update", new String[] {"autoupdate", "viaversion", "on"});
        verify(module, never()).setEnabled(any(), anyBoolean());
        verify(module, never()).setEntry(any(), anyString(), any(), anyBoolean());
        verify(module, never()).setAutoRestart(any(), any(), anyBoolean());
        verify(module, never()).setPreReleases(any(), anyString(), any());
    }

    @Test
    void serverSoftwareOnlyByCommandAndWithItsPermission() {
        UpdaterModule module = module();
        ServerCommands server = mock(ServerCommands.class);
        when(module.server()).thenReturn(server);
        when(server.versions()).thenReturn(List.of("26.3", "26.4"));
        Messages messages = mock(Messages.class);
        UpdateCommand command = command(module, messages);
        CommandSender admin = sender(true);
        when(admin.hasPermission(ServerCommands.PERMISSION)).thenReturn(true);

        command.execute(admin, "update", new String[] {"server"});
        command.execute(admin, "update", new String[] {"Server", "check"});
        verify(server, times(2)).check(admin);
        command.execute(admin, "update", new String[] {"server", "install"});
        verify(server).install(admin, null, false);
        command.execute(admin, "update", new String[] {"server", "install", "26.4"});
        verify(server).install(admin, "26.4", false);
        command.execute(admin, "update", new String[] {"server", "install", "26.4", "confirm"});
        verify(server).install(admin, "26.4", true);
        // wrong words: the help
        command.execute(admin, "update", new String[] {"server", "install", "26.4", "yes"});
        command.execute(admin, "update", new String[] {"server", "upgrade"});
        verify(server, times(3)).install(any(), any(), anyBoolean());
        verify(messages, times(2)).send(admin, "updater.help.wrong");
        verify(messages, times(2)).send(admin, "updater.help.server-software");

        command.execute(admin, "update", new String[] {"info", "server"});
        verify(server).info(admin, true);
        command.execute(admin, "update", new String[] {"prereleases", "server", "beta"});
        verify(module).setServerPreReleases(admin, PreReleases.of(PreReleases.Kind.BETA));
        verify(module, never()).setPreReleases(any(), anyString(), any());
        assertEquals(List.of("26.3", "26.4", "26.4 confirm"), command.nodes.serverVersions());
        assertTrue(command.nodes.infoChoices().contains("server"));

        // without cyberente.update.server: nothing about the server software
        CommandSender op = sender(false);
        command.execute(op, "update", new String[] {"server", "install"});
        verify(messages).send(op, "common.no-permission");
        command.execute(op, "update", new String[] {"info", "server"});
        verify(server, never()).info(eq(op), anyBoolean());
        verify(module).info(eq(op), eq("server"), any());
    }

    @Test
    void onOff() {
        assertEquals(Optional.of(true), UpdateSwitchCommands.onOff("On"));
        assertEquals(Optional.of(false), UpdateSwitchCommands.onOff("off"));
        assertEquals(Optional.empty(), UpdateSwitchCommands.onOff("an"));
    }

    @Test
    void infoAsksTheModuleForOneEntry() {
        UpdaterModule module = module();
        UpdateCommand command = command(module, mock(Messages.class));
        CommandSender op = sender(false);
        command.execute(op, "update", new String[] {"info", "ViaVersion"});
        verify(module).info(eq(op), eq("ViaVersion"), any());
        // without an entry or with too many words: the help
        command.execute(op, "update", new String[] {"info"});
        command.execute(op, "update", new String[] {"info", "a", "b"});
        verify(module, times(1)).info(any(), anyString(), any());
    }

    @Test
    void theInfoTogglesUseTheSubcommandWords() {
        assertEquals(UpdateCommand.NOTIFY, EntrySettings.Toggle.NOTIFY.word());
        assertEquals(UpdateCommand.AUTO_UPDATE, EntrySettings.Toggle.AUTO_UPDATE.word());
        assertEquals(UpdateCommand.INSTALL_MISSING, EntrySettings.Toggle.INSTALL_MISSING.word());
        assertEquals(UpdateCommand.PRE_RELEASES, EntrySettings.Toggle.PRE_RELEASES.word());
        assertEquals(UpdateCommand.MAJOR_UPDATES, EntrySettings.Toggle.MAJOR_UPDATES.word());
        assertEquals(UpdateCommand.ON, "on");
        assertEquals(UpdateCommand.OFF, "off");
    }
}
