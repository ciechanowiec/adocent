package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import java.nio.file.Path;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;

/**
 * The page a browser reads, rendered with the stock converter and one setting.
 *
 * <p>That one setting is the safe mode, and it is the one the command line renders with rather than
 * the stricter one the library defaults to, because the boundary a stricter mode would draw is
 * drawn earlier and wider here: every file this document pulls in has already been read against the
 * project repository, so a mode refusing a file of the repository would refuse a file adocent has
 * already allowed. Reading a URI is left off for the same reason read the other way: a remote
 * target has already stopped the run, so the only target the setting could ever be reached by is
 * one that got past that check, and fetching it would carry the conversion out of the repository
 * the check exists to keep it in. The two other formats are rendered without it too.
 *
 * @param document  the document to render
 * @param citations the conversion-local citation display repair
 */
record HtmlConversion(SourceDocument document, CitationTree citations) implements Rendering {

    @Override
    public void into(Path target) {
        new AsciidoctorEngine().rendered(this.document().file(), this.options(target), this.citations());
    }

    private Options options(Path target) {
        return Options.builder()
            .safe(SafeMode.UNSAFE)
            .standalone(true)
            .baseDir(this.document().directory())
            .toFile(target.toFile())
            .build();
    }
}
