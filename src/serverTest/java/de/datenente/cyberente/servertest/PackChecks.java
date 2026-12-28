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
package de.datenente.cyberente.servertest;

import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.updater.pack.ResourcePackListener;
import de.datenente.cyberente.updater.pack.ResourcePackSender;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;

/** What happens if the resource pack does not reach a player, with a player without a client. */
final class PackChecks {

    /** Longer than the wait before the second try. */
    private static final long RETRY_SECONDS = 7L;

    private final CoreServerTest test;
    private final CyberEnteCore core;

    PackChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
    }

    void run() {
        this.test.check("a resource pack that failed is sent once more, then there is a link", this::sendsAgain);
        this.test.check("who declines the resource pack gets a link", this::offersAfterDeclining);
    }

    /** The listener with counters in place of the pack. */
    private final class Delivery {

        final FakePlayer player = new FakePlayer(PackChecks.this.test);
        final AtomicInteger sent = new AtomicInteger();
        final AtomicInteger offered = new AtomicInteger();
        final ResourcePackListener listener = new ResourcePackListener(
                receiver -> this.sent.incrementAndGet(),
                receiver -> this.offered.incrementAndGet(),
                PackChecks.this.core.getTaskScheduler(),
                PackChecks.this.test.getLogger());

        void report(UUID pack, Status status) throws Exception {
            PackChecks.this.test.onServer(() -> {
                this.listener.onResourcePackStatus(
                        new PlayerResourcePackStatusEvent(this.player.player(), pack, status));
                return null;
            });
        }

        void expect(int sent, int offered) {
            CoreServerTest.isTrue(
                    this.sent.get() == sent && this.offered.get() == offered,
                    "sent " + this.sent + ", offered " + this.offered);
        }
    }

    private void sendsAgain() throws Exception {
        Delivery delivery = new Delivery();
        delivery.report(UUID.randomUUID(), Status.FAILED_DOWNLOAD);
        delivery.report(ResourcePackSender.PACK_ID, Status.FAILED_DOWNLOAD);
        delivery.expect(0, 0);
        TimeUnit.SECONDS.sleep(RETRY_SECONDS);
        delivery.expect(1, 0);
        delivery.report(ResourcePackSender.PACK_ID, Status.FAILED_DOWNLOAD);
        delivery.expect(1, 1);
    }

    private void offersAfterDeclining() throws Exception {
        Delivery delivery = new Delivery();
        delivery.report(ResourcePackSender.PACK_ID, Status.SUCCESSFULLY_LOADED);
        delivery.expect(0, 0);
        delivery.report(ResourcePackSender.PACK_ID, Status.DECLINED);
        delivery.expect(0, 1);
    }
}
