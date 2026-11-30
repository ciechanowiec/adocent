package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.ExternalAnswer;
import eu.ciechanowiec.adocent.host.ExternalCall;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * A rendered PDF written again by qpdf, smaller and with the same content.
 *
 * <p>The PDF backend embeds a picture with the compression the program that saved it chose, and it
 * writes every dictionary of the document as an object of its own. qpdf deflates every compressed
 * stream again at the strongest level and packs the dictionaries into object streams. The pass is
 * lossless: a deflated picture is decoded down to its samples, row filtering included, and those same
 * samples are deflated again without row filtering, so the pixels a reader decodes are the bytes they
 * were. A JPEG picture is copied unchanged, because the default decoding level leaves an encoding made
 * for pictures alone. Object streams need PDF 1.5, which is the version the written file declares.
 *
 * <p>The rendering is written to a file outside the project of the author, which qpdf reads while it
 * writes a second such file, and the second file is then moved onto the target. Both files qpdf opens
 * are named as PDF files, because a system may confine qpdf to files named that way, as the AppArmor
 * profile Ubuntu ships with it does, and a target such as the scratch file of an export is named
 * otherwise. A rendering that takes several passes, as floating footnotes do, finishes all of them
 * before qpdf is called once. Both intermediates are removed once the call has ended, whichever way it
 * turns out.
 *
 * <p>Only a call that ends without any complaint is accepted. qpdf names a damaged structure it repaired
 * with a warning and a distinct exit code, and a PDF that needed repairing is not one the backend
 * should have written, so a warning fails the conversion rather than leaving the repaired file standing.
 *
 * <p>The document identifier is derived from the content rather than drawn at random, so the same
 * rendering always gives the same file.
 *
 * @param pdf     the conversion that renders the PDF
 * @param command the qpdf executable to call
 */
record CompactedPdf(Rendering pdf, QpdfCommand command) implements Rendering {

    private static final String PREFIX = "adocent-pdf";

    private static final String SUFFIX = ".pdf";

    private static final int SUCCESS = 0;

    @Override
    public void into(Path target) {
        Path rendered = staged();
        try {
            this.pdf().into(rendered);
            this.compacted(rendered, target);
        } finally {
            discarded(rendered);
        }
    }

    private void compacted(Path source, Path target) {
        Path written = staged();
        try {
            ProcessBuilder builder = new ProcessBuilder(this.arguments(source, written)).redirectErrorStream(true);
            ExternalAnswer answer = this.answered(builder);
            if (answer.code() != SUCCESS) {
                throw new FailedRunException(
                    "The %s command refused the PDF, saying: %s"
                        .formatted(this.command().executable(), answer.text().strip())
                );
            }
            moved(written, target);
        } finally {
            discarded(written);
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
                "The %s command did not finish the PDF compression: %s"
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
                "The PDF compression needs the %s command, which could not be called"
                    .formatted(this.command().executable()),
                exception
            );
        }
    }

    private List<String> arguments(Path source, Path target) {
        return List.of(
            this.command().executable(),
            "--deterministic-id",
            "--object-streams=generate",
            "--recompress-flate",
            "--compression-level=9",
            source.toAbsolutePath().toString(),
            target.toAbsolutePath().toString()
        );
    }

    private static Path staged() {
        try {
            return Files.createTempFile(PREFIX, SUFFIX);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The PDF conversion cannot create the files it compresses the PDF through", exception
            );
        }
    }

    /*
     * The written file stands outside the project and the target inside it, which can be another file
     * system, so the move may be a copy followed by a deletion rather than a rename.
     */
    private static void moved(Path written, Path target) {
        try {
            Files.move(written, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The compressed PDF cannot be moved to %s".formatted(target), exception
            );
        }
    }

    /*
     * Takes an intermediate away once the call has ended. What went wrong is what the run reports,
     * so a cleanup that cannot finish leaves the intermediate where it lies rather than raising a
     * second failure over the one already on its way out and saying nothing of it.
     */
    private static void discarded(Path intermediate) {
        try {
            Files.deleteIfExists(intermediate);
        } catch (IOException _) {
            // The intermediate is written outside the project of the author and is nothing they read.
        }
    }
}
