package eu.ciechanowiec.adocent.preview;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * What the copy of adocent inside the runtime image answers about one update.
 *
 * <p>An update is answered once about its rendering, and a rendered update is answered once more
 * about its lint, unless a newer update replaced its state before the lint began. Every answer names
 * the update it is about, because the answers about lints arrive while later updates are under way.
 */
public sealed interface WorkerAnswer
    permits WorkerAnswer.Rendered, WorkerAnswer.RenderFailed, WorkerAnswer.StateUnseen, WorkerAnswer.Linted,
    WorkerAnswer.LintFailed {

    /**
     * The field naming the update an answer is about.
     */
    String UPDATE = "update";

    /**
     * The field naming what kind of answer a line holds.
     */
    String ANSWER = "answer";

    /**
     * Gives the number of the update the answer is about.
     *
     * @return the number the request carried
     */
    long update();

    /**
     * Writes the answer as one line.
     *
     * @return the line holding the answer
     */
    String line();

    /**
     * Reads an answer from the line the copy of adocent inside the image wrote.
     *
     * @param line the line holding the answer
     * @return the answer
     * @throws FailedRunException when the line holds no answer
     */
    static WorkerAnswer of(String line) {
        JsonNode read = ExchangeJson.parsed(line);
        long update = read.path(UPDATE).asLong();
        return switch (read.path(ANSWER).asString()) {
            case Rendered.KIND -> Rendered.read(update, read);
            case RenderFailed.KIND -> new RenderFailed(update, read.path(RenderFailed.REASON).asString());
            case StateUnseen.KIND -> new StateUnseen(update);
            case Linted.KIND -> new Linted(update, read.path(Linted.FINDINGS));
            case LintFailed.KIND -> new LintFailed(update, read.path(LintFailed.REASON).asString());
            default -> throw new FailedRunException(
                "The preview exchange carried an answer of no known kind: %s".formatted(line)
            );
        };
    }

    /**
     * The update rendered.
     *
     * @param update   the number of the update
     * @param html     the rendered page
     * @param marks    the source location of each marked block, as an array of path and line pairs
     * @param files    every file the rendering read, relative to the project repository root
     * @param changes  every run of source lines that differs from the last commit, as an array of objects
     * @param pictures every local image whose file differs from the last commit, as an array of objects
     * @param blobs    the Base64 bytes of each committed object the host didn't hold, by object name
     */
    record Rendered(
        long update, String html, JsonNode marks, List<String> files, JsonNode changes, JsonNode pictures,
        JsonNode blobs
    ) implements WorkerAnswer {

        static final String KIND = "rendered";

        private static final String HTML = "html";

        private static final String MARKS = "marks";

        private static final String FILES = "files";

        private static final String CHANGES = "changes";

        private static final String PICTURES = "pictures";

        private static final String BLOBS = "blobs";

        /**
         * Copies the files so that the answer states what it was given.
         */
        public Rendered {
            files = List.copyOf(files);
        }

        @Override
        public List<String> files() {
            return List.copyOf(this.files);
        }

        @Override
        public String line() {
            ObjectNode written = ExchangeJson.answer(this.update(), KIND);
            written.put(HTML, this.html());
            written.set(MARKS, this.marks());
            this.files().forEach(written.putArray(FILES)::add);
            written.set(CHANGES, this.changes());
            written.set(PICTURES, this.pictures());
            written.set(BLOBS, this.blobs());
            return ExchangeJson.line(written);
        }

        private static Rendered read(long update, JsonNode read) {
            return new Rendered(
                update,
                read.path(HTML).asString(),
                read.path(MARKS),
                read.path(FILES).valueStream().map(JsonNode::asString).toList(),
                arrayAt(read, CHANGES),
                arrayAt(read, PICTURES),
                read.path(BLOBS).isObject() ? read.path(BLOBS) : JsonMapper.shared().createObjectNode()
            );
        }

        private static JsonNode arrayAt(JsonNode read, String field) {
            return read.path(field).isArray() ? read.path(field) : JsonMapper.shared().createArrayNode();
        }
    }

    /**
     * The update didn't render.
     *
     * @param update the number of the update
     * @param reason the diagnostic naming what stopped the rendering
     */
    record RenderFailed(long update, String reason) implements WorkerAnswer {

        static final String KIND = "render-failed";

        private static final String REASON = "reason";

        @Override
        public String line() {
            return ExchangeJson.line(ExchangeJson.answer(this.update(), KIND).put(REASON, this.reason()));
        }
    }

    /**
     * The files inside the image didn't come to the states the update named in time.
     *
     * @param update the number of the update
     */
    record StateUnseen(long update) implements WorkerAnswer {

        static final String KIND = "state-unseen";

        @Override
        public String line() {
            return ExchangeJson.line(ExchangeJson.answer(this.update(), KIND));
        }
    }

    /**
     * The state the update rendered was linted.
     *
     * @param update   the number of the update
     * @param findings the findings, as the array the machine answer of a lint run holds
     */
    record Linted(long update, JsonNode findings) implements WorkerAnswer {

        static final String KIND = "linted";

        private static final String FINDINGS = "findings";

        @Override
        public String line() {
            return ExchangeJson.line(ExchangeJson.answer(this.update(), KIND).set(FINDINGS, this.findings()));
        }
    }

    /**
     * The state the update rendered couldn't be linted.
     *
     * @param update the number of the update
     * @param reason the diagnostic naming what stopped the lint
     */
    record LintFailed(long update, String reason) implements WorkerAnswer {

        static final String KIND = "lint-failed";

        private static final String REASON = "reason";

        @Override
        public String line() {
            return ExchangeJson.line(ExchangeJson.answer(this.update(), KIND).put(REASON, this.reason()));
        }
    }
}
