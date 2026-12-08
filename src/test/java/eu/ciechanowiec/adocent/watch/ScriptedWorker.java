package eu.ciechanowiec.adocent.watch;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.Pipe;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import lombok.SneakyThrows;

/*
 * The other side of a preview played from a script, for the answers the real worker gives only under
 * conditions a test can't arrange on demand.
 *
 * It answers the first request with the lines of its script, reads every request that follows, and
 * ends its answers when it is closed, after the lines its script gives that moment. A script that ends
 * on the first request ends its answers there, as a worker that stopped does.
 */
final class ScriptedWorker implements WorkerChannel {

    private static final String RENDERED
        = "{\"update\":1,\"answer\":\"rendered\",\"html\":\"<p>x</p>\",\"marks\":[],\"files\":[\"README.adoc\"]}\n";

    private static final String INTERRUPTED = "{\"update\":1,\"answer\":\"lint-failed\",\"reason\":\"interrupted\"}\n";

    private final Script script;

    private final List<String> requests;

    private final BufferedWriter answering;

    private final BufferedReader answers;

    private final ReentrantLock lock;

    private final AtomicBoolean closed;

    private ScriptedWorker(Script script, Pipe pipe) {
        this.script = script;
        this.requests = new CopyOnWriteArrayList<>();
        this.answering = new BufferedWriter(
            new OutputStreamWriter(Channels.newOutputStream(pipe.sink()), StandardCharsets.UTF_8)
        );
        this.answers = new BufferedReader(
            new InputStreamReader(Channels.newInputStream(pipe.source()), StandardCharsets.UTF_8)
        );
        this.lock = new ReentrantLock();
        this.closed = new AtomicBoolean();
    }

    /**
     * Answers the first request with the given lines and reads every further request until closed.
     *
     * @param answers the lines the first request is answered with
     * @return the scripted worker
     */
    static ScriptedWorker answering(String answers) {
        return played(new Script(answers, "", false));
    }

    /**
     * Answers the first request with a rendering and answers once closed that the lint of that rendering
     * was interrupted, as a worker whose lint the closing of the run interrupted does.
     *
     * @return the scripted worker
     */
    static ScriptedWorker interruptedOnClose() {
        return played(new Script(RENDERED, INTERRUPTED, false));
    }

    /**
     * Reads the first request without answering it and then ends.
     *
     * @return the scripted worker
     */
    static ScriptedWorker ending() {
        return played(new Script("", "", true));
    }

    @Override
    public boolean sent(String line) {
        this.lock.lock();
        try {
            boolean open = !this.closed.get();
            if (open) {
                this.read(line);
            }
            return open;
        } finally {
            this.lock.unlock();
        }
    }

    @Override
    public BufferedReader answers() {
        return this.answers;
    }

    @Override
    public void close() {
        this.lock.lock();
        try {
            if (!this.closed.get()) {
                this.ended(this.script.farewell());
            }
        } finally {
            this.lock.unlock();
        }
    }

    @SneakyThrows
    private static ScriptedWorker played(Script script) {
        return new ScriptedWorker(script, Pipe.open());
    }

    private void read(String line) {
        this.requests.add(line);
        boolean first = this.requests.size() == 1;
        if (first && this.script.ending()) {
            this.ended(this.script.first());
        } else if (first) {
            this.written(this.script.first());
        }
    }

    private void ended(String lines) {
        this.written(lines);
        this.closed.set(true);
        try {
            this.answering.close();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void written(String lines) {
        try {
            this.answering.write(lines);
            this.answering.flush();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /*
     * What the worker answers the first request with, what it answers as it is closed, and whether it
     * ends on the first request instead of reading further ones.
     */
    private record Script(String first, String farewell, boolean ending) {
    }
}
