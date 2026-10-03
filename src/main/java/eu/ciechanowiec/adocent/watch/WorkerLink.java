package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

/**
 * The host's end of the exchange: one request out and its rendering answer back, with the lint
 * answers handed on as they arrive.
 *
 * <p>The answers are read on a thread of their own, because the answers about lints arrive whenever
 * a lint ends, including while the host waits for the rendering of a later update. A line that holds
 * no answer is passed on as what the other side reported rather than ending the exchange, since the
 * copy of adocent inside the image writes nothing else there and a stray line is a complaint of
 * whatever wrote it.
 */
final class WorkerLink implements AutoCloseable {

    private static final String NAME = "adocent-answers";

    private final WorkerChannel channel;

    private final Map<Long, CompletableFuture<Optional<WorkerAnswer>>> awaited;

    private final CountDownLatch ended;

    /**
     * Starts reading the answers of a channel.
     *
     * @param channel the channel to the other side
     * @param lints   what receives every answer about a lint
     * @param stray   what receives every line that holds no answer
     */
    WorkerLink(WorkerChannel channel, LintAnswers lints, Consumer<String> stray) {
        this.channel = channel;
        this.awaited = new ConcurrentHashMap<>();
        this.ended = new CountDownLatch(1);
        Thread.ofVirtual().name(NAME).start(() -> this.read(lints, stray));
    }

    /**
     * Asks for one update and waits for the answer about its rendering.
     *
     * @param request the update to ask for
     * @return the answer about the rendering, or nothing when the other side ended first
     */
    Optional<WorkerAnswer> rendered(UpdateRequest request) {
        CompletableFuture<Optional<WorkerAnswer>> answer = new CompletableFuture<>();
        this.awaited.put(request.update(), answer);
        if (this.ended() || !this.channel.sent(request.line())) {
            answer.complete(Optional.empty());
        }
        return answer.join();
    }

    /**
     * Tells whether the other side ended.
     *
     * @return whether no answer can come any more
     */
    boolean ended() {
        return this.ended.getCount() == 0;
    }

    /**
     * Stops waiting for every answer still awaited, as though the other side had ended.
     */
    void released() {
        this.awaited.values().forEach(answer -> answer.complete(Optional.empty()));
    }

    @Override
    public void close() {
        this.channel.close();
    }

    private void read(LintAnswers lints, Consumer<String> stray) {
        try {
            this.channel.answers().lines().forEach(line -> this.delivered(line, lints, stray));
        } catch (UncheckedIOException _) {
            // A channel that breaks has ended, which the waiting callers are told below.
        } finally {
            this.ended.countDown();
            this.released();
        }
    }

    private void delivered(String line, LintAnswers lints, Consumer<String> stray) {
        Optional<WorkerAnswer> read = readable(line);
        read.filter(Linted.class::isInstance).map(Linted.class::cast).ifPresent(lints.linted());
        read.filter(LintFailed.class::isInstance).map(LintFailed.class::cast).ifPresent(lints.unlinted());
        read.filter(answer -> !(answer instanceof Linted || answer instanceof LintFailed))
            .ifPresent(
                answer -> Optional.ofNullable(this.awaited.remove(answer.update()))
                    .ifPresent(waiting -> waiting.complete(Optional.of(answer)))
            );
        if (read.isEmpty() && !line.isBlank()) {
            stray.accept(line);
        }
    }

    private static Optional<WorkerAnswer> readable(String line) {
        try {
            return Optional.of(WorkerAnswer.of(line));
        } catch (FailedRunException _) {
            return Optional.empty();
        }
    }
}
