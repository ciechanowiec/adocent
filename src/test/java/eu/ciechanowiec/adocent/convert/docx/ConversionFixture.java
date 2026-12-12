package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * An AsciiDoc document kept beside the tests and the DOCX the writer makes of it.
 *
 * <p>The document is prepared, rendered as DocBook, marked and written exactly as a DOCX conversion
 * does all of that before it applies its corrections, so the archive read here is the archive the
 * corrections meet in a real run, and the marks read here are the marks it was written from.
 *
 * @param root   the temporary repository
 * @param source the basename of the document kept beside the tests
 */
public record ConversionFixture(Path root, String source) {

    private static final String SKELETON = "fixture";

    private static final String PICTURE = "picture.png";

    /*
     * The table of contents, and the break of the page the formatting writes after it once it fills it
     * with an entry for every heading.
     */
    private static final Pattern CONTENTS = Pattern.compile(
        "<w:sdt>.*?</w:sdt>(?:<w:p><w:pPr>(?:(?!</w:p>).)*?<w:br w:type=\"page\" /></w:r></w:p>)?", Pattern.DOTALL
    );

    ConversionFixture(Path root) {
        this(root, "example-boxes");
    }

    /**
     * Writes the archive the writer makes of the fixture document, which shows something of every
     * kind a correction touches: prose, lists, tables, pictures, code, notes and a bibliography.
     *
     * @param root the temporary repository
     * @return the archive, as the writer wrote it
     */
    static Path skeleton(Path root) {
        ConvertWorkspace.at(root).carried(PICTURE);
        return new ConversionFixture(root, SKELETON).archive();
    }

    /**
     * Takes the table of contents out of a document part, so that what the writer wrote and what the
     * formatting made of it are compared for the words of the body alone.
     *
     * @param document the document part
     * @return the part without its table of contents
     */
    static String body(String document) {
        return CONTENTS.matcher(document).replaceFirst("");
    }

    public DocxArchive formatted() {
        Path path = this.target();
        this.conversion().written(path).formatting(path).applied();
        return DocxArchive.read(path);
    }

    public Path archive() {
        Path path = this.target();
        this.conversion().written(path);
        return path;
    }

    DocxIntermediate intermediate() {
        return this.conversion().intermediate();
    }

    private Path target() {
        return this.root().resolve(this.source() + ".docx");
    }

    private DocxConversion conversion() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        SafePath path = workspace.carried(this.source() + ".adoc");
        ParsedDocument parsed = workspace.parsed(path);
        return DocxConversion.of(new SourceDocument(path, parsed.document().language()), parsed, workspace.resources());
    }
}
