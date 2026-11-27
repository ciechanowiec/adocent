package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import lombok.SneakyThrows;

/**
 * An AsciiDoc document and the real Pandoc archive produced from its prepared DocBook.
 *
 * <p>The DocBook is prepared as a DOCX conversion prepares it, so the marks read here are the marks
 * the recorded archive was written from.
 *
 * @param root   the temporary repository
 * @param source the shared basename of the source and recorded archive
 */
record ConversionFixture(Path root, String source) {

    ConversionFixture(Path root) {
        this(root, "example-boxes");
    }

    DocxArchive formatted() {
        Path path = this.archive();
        this.intermediate().formatting(path).applied();
        return DocxArchive.read(path);
    }

    @SneakyThrows
    Path archive() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        String encoded = Files.readString(workspace.carried(this.source() + "-pandoc.docx.b64").value());
        return Files.write(this.root().resolve(this.source() + ".docx"), Base64.getMimeDecoder().decode(encoded));
    }

    DocxIntermediate intermediate() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        SafePath path = workspace.carried(this.source() + ".adoc");
        return DocxIntermediate.of(
            new DocbookText(
                new SourceDocument(path),
                new AdmonitionLabels(new CitationTree(new CitationReading(workspace.parsed(path))))
            ).rendered()
        );
    }
}
