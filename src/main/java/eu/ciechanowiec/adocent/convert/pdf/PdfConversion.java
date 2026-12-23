package eu.ciechanowiec.adocent.convert.pdf;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.convert.rendering.Rendering;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.extension.Treeprocessor;

/**
 * The document a reader prints, rendered with a theme and a Ruby styling loaded beside it.
 *
 * <p>Two things separate this from the page a browser reads. The theme decides what the rendering
 * looks like, and the Ruby styling loaded into the engine decides the handful of things a theme
 * cannot say: how a wide code block is fitted, how a table cell is aligned, what an example block
 * marked good or bad is colored, and how a bibliography record is drawn.
 *
 * <p>The font directories are given in the order they are searched. A project naming a directory has
 * it read first, the directory the adocent archive carries follows it, and the directory the PDF
 * backend ships closes the list, because the carried theme is written against the faces found there.
 *
 * <p>The directory a theme names another theme from is the directory the carried theme stands in,
 * whichever theme the conversion reads. A project theme therefore extends the carried one by naming
 * it, and inherits the house style instead of restating it. The theme itself is named by its whole
 * path, so naming the directory decides nothing about which theme is read.
 *
 * @param document    the document to render
 * @param preparation the conversion-local section and citation preparation
 * @param resources   the theme and the fonts the rendering reads
 */
@SuppressFBWarnings(
    justification = "Asciidoctor registers the tree processor itself, and a JRuby extension cannot be copied",
    value = "EI_EXPOSE_REP"
)
public record PdfConversion(SourceDocument document, Treeprocessor preparation, ConversionResources resources)
                           implements
                           Rendering {

    private static final String THEME = "pdf-theme";

    private static final String FONTS = "pdf-fontsdir";

    private static final String THEMES = "pdf-themesdir";

    /*
     * What Asciidoctor PDF expands to the font directory of the backend itself. It closes the list
     * rather than replacing it, so a face the carried theme falls back to is still found.
     */
    private static final String BACKEND_FONTS = "GEM_FONTS_DIR";

    @Override
    public void into(Path target) {
        if (this.resources().configured().footnotes() == FootnotePlacement.FLOATING) {
            PdfPasses.rendered(manifest -> this.pass(target, manifest.toString()));
        } else {
            this.pass(target, "");
        }
    }

    /*
     * The converter goes on without a picture it cannot draw, so the pass is asked what it left out once
     * it has ended. A conversion of several passes stops after the first of them that way.
     */
    private void pass(Path target, String manifest) {
        UndrawnPictures undrawn = new UndrawnPictures(this.resources().repository().root());
        StyledEngine.engine().rendered(
            this.document().file(), this.options(target, manifest, undrawn), this.preparation()
        );
        undrawn.refused();
    }

    private Options options(Path target, String manifest, UndrawnPictures undrawn) {
        return Options.builder()
            .backend("pdf")
            .safe(SafeMode.UNSAFE)
            .sourcemap(true)
            .standalone(true)
            .baseDir(this.document().directory())
            .toFile(target.toFile())
            .attributes(this.attributes(manifest, undrawn))
            .build();
    }

    private Attributes attributes(String manifest, UndrawnPictures undrawn) {
        return this.document().wording().builder()
            .attribute("adocent-footnotes", this.resources().configured().footnotes().value())
            .attribute("adocent-footnote-layout", manifest)
            .attribute("adocent-undrawn-pictures", undrawn)
            .attribute("producer", "")
            .attribute("compress", "")
            .attribute(THEME, this.resources().theme().toString())
            .attribute(THEMES, this.resources().themes().toString())
            .attribute(FONTS, this.fonts())
            .build();
    }

    private String fonts() {
        return Stream.concat(
            this.resources().fonts().stream().map(Path::toString), Stream.of(BACKEND_FONTS)
        ).collect(Collectors.joining(","));
    }
}
