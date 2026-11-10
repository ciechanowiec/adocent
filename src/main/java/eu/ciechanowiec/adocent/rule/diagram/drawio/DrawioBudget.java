package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * One asset's fixed resource boundaries, shared by every decoding layer and graph page.
 *
 * <p>Refusing work at a boundary is an operational failure. It proves nothing about the graph.
 */
final class DrawioBudget {

    static final int TEXT_BYTES = 8 * 1024 * 1024;

    private static final long EXPANDED_BYTES = 32L * 1024 * 1024;

    private static final long DURATION = Duration.ofSeconds(10).toNanos();

    private static final int IDENTIFIER = 512;

    private static final int FINDINGS = 1000;

    private final long started;

    private final AtomicLong findings;

    private final AtomicLong expanded;

    DrawioBudget() {
        this(System.nanoTime());
    }

    DrawioBudget(long started) {
        this.started = started;
        this.expanded = new AtomicLong();
        this.findings = new AtomicLong();
    }

    void finding() {
        this.tick();
        atMost(this.findings.incrementAndGet(), FINDINGS, "findings per asset");
    }

    static void identifier(String identifier) {
        atMost(identifier.length(), IDENTIFIER, "identifier characters");
    }

    void expanded(int size) {
        this.tick();
        if (size > TEXT_BYTES || this.expanded.addAndGet(size) > EXPANDED_BYTES) {
            throw refused("expanded text");
        }
    }

    void tick() {
        if (System.nanoTime() - this.started > DURATION) {
            throw refused("processing time");
        }
    }

    static void atMost(long count, long maximum, String resource) {
        if (count > maximum) {
            throw refused(resource);
        }
    }

    private static FailedRunException refused(String resource) {
        return new FailedRunException("Draw.io assessment exceeded its " + resource + " limit; reduce the asset");
    }
}
