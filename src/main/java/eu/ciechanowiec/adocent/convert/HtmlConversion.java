package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import java.nio.file.Path;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;

/**
 * The page a browser reads, rendered the way the previous documentation project rendered it.
 *
 * <p>The previous project rendered a page with the stock converter and one setting, and this reads
 * the same. The safe mode is the one the command line renders with rather than the stricter one the
 * library defaults to, because the boundary a stricter mode would draw is drawn earlier and wider
 * here: every file this document pulls in has already been read against the project repository, so a
 * mode refusing a file of the repository would refuse a file adocent has already allowed.
 *
 * @param document the document to render
 */
record HtmlConversion(SourceDocument document) implements Rendering {

    @Override
    public void into(Path target) {
        new AsciidoctorEngine().rendered(this.document().file(), this.options(target));
    }

    private Options options(Path target) {
        return Options.builder()
            .safe(SafeMode.UNSAFE)
            .standalone(true)
            .baseDir(this.document().directory())
            .toFile(target.toFile())
            .attributes(Attributes.builder().allowUriRead(true).build())
            .build();
    }
}
