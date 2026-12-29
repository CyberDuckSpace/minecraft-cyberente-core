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
package de.datenente.cyberente.utils;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ends a plugin safely: an error in one part does not skip the others. Each part is added right after it was started and
 * the last one ends first, so nothing is asked for a part that never ran.
 *
 * <pre>{@code
 * // onEnable
 * this.shutdown = new Shutdown(getLogger());
 * this.missions.start();
 * this.shutdown.add("missions", this.missions::close);
 *
 * // onDisable: tasks first, so none touches what is being closed
 * if (this.shutdown == null) return;
 * this.shutdown.now("tasks", this.scheduler::shutdown);
 * this.shutdown.run();
 * }</pre>
 *
 * <p>On the thread that enables and disables the plugin.
 */
public final class Shutdown {

    private record Step(String name, Runnable end) {}

    private final Logger logger;
    private final Deque<Step> steps = new ArrayDeque<>();

    public Shutdown(Logger logger) {
        this.logger = logger;
    }

    /** @param name of the part, for the log */
    public void add(String name, Runnable end) {
        this.steps.push(new Step(name, end));
    }

    /** Runs all parts, each once. */
    public void run() {
        while (!this.steps.isEmpty()) {
            Step step = this.steps.pop();
            now(step.name(), step.end());
        }
    }

    /** Runs something at once with the same care, for what has to come before all parts. */
    public void now(String name, Runnable end) {
        try {
            end.run();
        } catch (RuntimeException | LinkageError ex) {
            // A class can be missing if the jar was replaced while the server was running
            this.logger.log(Level.WARNING, "Error while ending: " + name, ex);
        }
    }
}
