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
package de.datenente.cyberente.messages;

import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import java.util.Collection;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The commands of this server, so {@link CommandLinks} knows which words of a text are one. On any thread. */
public final class KnownCommands {

    private volatile @Nullable CommandNode<?> root;

    /** @param root of all commands; what is registered later comes into the same one */
    public void read(CommandNode<?> root) {
        this.root = root;
    }

    /** Without them every first word counts as a command (tests, and while the server starts). */
    boolean isReady() {
        return this.root != null;
    }

    /** @return empty if there is no such command */
    Optional<Place> find(String command) {
        CommandNode<?> all = this.root;
        return all == null
                ? Optional.empty()
                : Optional.ofNullable(all.getChild(command)).map(Place::new);
    }

    /** How far a command is typed. */
    record Place(CommandNode<?> node) {

        /** Empty for the commands of Minecraft: Paper does not tell what is in them. */
        private Optional<Collection<? extends CommandNode<?>>> next() {
            CommandNode<?> typed = this.node.getRedirect() == null ? this.node : this.node.getRedirect();
            try {
                return Optional.of(typed.getChildren());
            } catch (UnsupportedOperationException ownOfTheGame) {
                return Optional.empty();
            }
        }

        private static boolean isArgument(CommandNode<?> node) {
            return node instanceof ArgumentCommandNode<?, ?>;
        }

        /** With another fixed word. */
        Optional<Place> word(String word) {
            return next().stream()
                    .flatMap(Collection::stream)
                    .filter(node -> !isArgument(node) && node.getName().equals(word))
                    .findFirst()
                    .map(Place::new);
        }

        /** With any word, for example a name; the last argument of a command often takes several. */
        Optional<Place> argument() {
            Optional<Collection<? extends CommandNode<?>>> next = next();
            if (next.isEmpty() || next.get().isEmpty() && isArgument(this.node)) return Optional.of(this);
            return next.get().stream().filter(Place::isArgument).findFirst().map(Place::new);
        }

        /** With something the player chooses; some of our commands have a fixed word for each choice. */
        Optional<Place> choice() {
            return argument()
                    .or(() -> next().stream()
                            .flatMap(Collection::stream)
                            .findFirst()
                            .map(Place::new));
        }
    }
}
