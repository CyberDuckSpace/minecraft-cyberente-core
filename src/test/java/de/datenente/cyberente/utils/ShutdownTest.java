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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class ShutdownTest {

    private final Logger logger = mock(Logger.class);
    private final Shutdown shutdown = new Shutdown(this.logger);
    private final List<String> ended = new ArrayList<>();

    @Test
    void theLastPartEndsFirstAndAnErrorSkipsNothing() {
        this.shutdown.add("database", () -> this.ended.add("database"));
        this.shutdown.add("broken", () -> {
            throw new IllegalStateException();
        });
        this.shutdown.add("old jar", () -> {
            throw new NoClassDefFoundError();
        });
        this.shutdown.add("missions", () -> this.ended.add("missions"));
        this.shutdown.now("tasks", () -> this.ended.add("tasks"));
        this.shutdown.run();
        this.shutdown.run();
        assertEquals(List.of("tasks", "missions", "database"), this.ended);
        verify(this.logger, times(2)).log(eq(Level.WARNING), anyString(), any(Throwable.class));
    }
}
