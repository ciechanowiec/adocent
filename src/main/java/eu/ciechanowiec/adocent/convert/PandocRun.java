package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.facts.RenderLabel;
import eu.ciechanowiec.adocent.host.ExternalAnswer;
import eu.ciechanowiec.adocent.host.ExternalCall;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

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

    private static final String CONTENTS = "--toc";

    private static final String CONTENTS_DEPTH = "--toc-depth=5";

    private static final String REFERENCE = "--reference-doc=";

    private static final String OUTPUT = "--output";

    private static final int SUCCESS = 0;

    /**
     * Writes one DOCX out of one DocBook document.
     *
     * @param docbook   the DocBook document to convert
     * @param reference the DOCX whose styles the output is written with
     * @param target    the file to write the DOCX to
     * @throws FailedRunException when Pandoc cannot be called, does not finish, or does not succeed
     */
    void converted(String docbook, Path reference, Path target) {
        Path written = staged(docbook);
        try {
            this.made(written, reference, target);
        } finally {
            discarded(written);
        }
    }

    private void made(Path source, Path reference, Path target) {
        ProcessBuilder builder = new ProcessBuilder(this.arguments(source, reference, target))
            .directory(this.document().directory())
            .redirectErrorStream(true);
        ExternalAnswer answer = this.answered(builder);
        if (answer.code() != SUCCESS) {
            throw new FailedRunException(
                "The %s command refused the document, saying: %s"
                    .formatted(this.command().executable(), answer.text().strip())
            );
        }
    }

    /*
     * A call that cannot be started and a call that started but gave no answer are told apart, because
     * the first asks the author to install the command and the second says what stopped the answer.
     * A thread asked to stop while the call is still running is left asked to stop, because the answer
     * that is no longer being waited for is nothing this caller may swallow the request for.
     */
    private ExternalAnswer answered(ProcessBuilder builder) {
        Process started = this.started(builder);
        try {
            return new ExternalCall(started, this.command().patience()).answered();
        } catch (IOException exception) {
            throw new FailedRunException(
                "The %s command did not finish the DOCX conversion: %s"
                    .formatted(this.command().executable(), exception.getMessage()),
                exception
            );
        }
    }

    private Process started(ProcessBuilder builder) {
        try {
            return builder.start();
        } catch (IOException exception) {
            throw new FailedRunException(
                "The DOCX conversion needs the %s command, which could not be called"
                    .formatted(this.command().executable()),
                exception
            );
        }
    }

    private List<String> arguments(Path source, Path reference, Path target) {
        return List.of(
            this.command().executable(),
            FROM,
            DOCBOOK,
            TO,
            DOCX,
            CONTENTS,
            CONTENTS_DEPTH,
            "--metadata=toc-title:" + WordingCatalog.carried().text(
                RenderLabel.RENDER_TOC_TITLE, this.document().language()
            ),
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
