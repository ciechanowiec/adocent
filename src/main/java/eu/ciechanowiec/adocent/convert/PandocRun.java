package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.ExternalCall;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * One call of Pandoc, which is what writes the DOCX a conversion produces.
 *
 * <p>The call is made in the directory of the document, because a DocBook document points at its
 * pictures by paths relative to where it was written and Pandoc resolves such a path against the
 * directory it was called in. It is made without a command shell, so nothing a path carries is ever
 * subject to shell word splitting, globbing, or substitution.
 *
 * <p>The DocBook reaches Pandoc as a file rather than down a pipe. Both say the same thing to it, and
 * a file cannot fill and stall the way a pipe one side writes to while the other is not yet reading
 * can. The file is written outside the project of the author and removed once the call has ended, so
 * an intermediate is left behind neither way the call turns out.
 *
 * @param command  the Pandoc executable to call
 * @param document the document being converted, which names the directory the call is made in
 */
record PandocRun(PandocCommand command, SourceDocument document) {

    private static final String PREFIX = "adocent-docbook";

    private static final String SUFFIX = ".xml";

    private static final String FROM = "--from";

    private static final String DOCBOOK = "docbook";

    private static final String TO = "--to";

    private static final String DOCX = "docx";

    private static final String REFERENCE = "--reference-doc=";

    private static final String OUTPUT = "--output";

    private static final int SUCCESS = 0;

    /**
     * Writes one DOCX out of one DocBook document.
     *
     * @param docbook   the DocBook document to convert
     * @param reference the DOCX whose styles the output is written with
     * @param target    the file to write the DOCX to
     * @throws FailedRunException when Pandoc cannot be called or does not succeed
     */
    void converted(String docbook, Path reference, Path target) {
        Path written = staged(docbook);
        try {
            this.made(written, reference, target);
        } finally {
            discarded(written);
        }
    }

    /*
     * A thread asked to stop while the call is still running is left asked to stop, because the answer
     * that is no longer being waited for is nothing this caller may swallow the request for.
     */
    private void made(Path source, Path reference, Path target) {
        ProcessBuilder builder = new ProcessBuilder(this.arguments(source, reference, target))
            .directory(this.document().directory())
            .redirectErrorStream(true);
        try {
            this.answered(new ExternalCall(builder.start()));
        } catch (IOException exception) {
            throw new FailedRunException(this.uncallable(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FailedRunException(this.uncallable(), exception);
        }
    }

    /*
     * What the call wrote is drained before the wait, because a call whose output nobody reads can
     * fill the pipe it writes to and never reach its own end. The call is ended however that turns
     * out, so a conversion stopping here leaves nothing of itself still running.
     */
    private void answered(ExternalCall call) throws IOException, InterruptedException {
        try {
            String said = call.said();
            this.ended(call.ended(), said);
        } finally {
            call.discarded();
        }
    }

    /*
     * A call that had to be ended is told apart from one that refused the document, because what it
     * wrote before it was ended says nothing about why it never finished and would read as the reason
     * if it were reported as one.
     */
    private void ended(Optional<Integer> code, String said) {
        int returned = code.orElseThrow(
            () -> new FailedRunException(
                "The %s command did not finish and was ended".formatted(this.command().executable())
            )
        );
        if (returned != SUCCESS) {
            throw new FailedRunException(
                "The %s command refused the document, saying: %s"
                    .formatted(this.command().executable(), said.strip())
            );
        }
    }

    private String uncallable() {
        return "The DOCX conversion needs the %s command, which could not be called"
            .formatted(this.command().executable());
    }

    private List<String> arguments(Path source, Path reference, Path target) {
        return List.of(
            this.command().executable(),
            FROM,
            DOCBOOK,
            TO,
            DOCX,
            "--metadata=lang:" + this.document().languageTag(),
            REFERENCE + reference.toAbsolutePath(),
            OUTPUT,
            target.toAbsolutePath().toString(),
            source.toAbsolutePath().toString()
        );
    }

    private static Path staged(String docbook) {
        try {
            Path written = Files.createTempFile(PREFIX, SUFFIX);
            Files.writeString(written, docbook);
            return written;
        } catch (IOException exception) {
            throw new FailedRunException(
                "The DOCX conversion cannot write the document it hands to the converter", exception
            );
        }
    }

    /*
     * Takes the intermediate away once the call has ended. What went wrong is what the run reports,
     * so a cleanup that cannot finish leaves the intermediate where it lies rather than raising a
     * second failure over the one already on its way out and saying nothing of it.
     */
    private static void discarded(Path written) {
        try {
            Files.deleteIfExists(written);
        } catch (IOException _) {
            // The intermediate is written outside the project of the author and is nothing they read.
        }
    }
}
