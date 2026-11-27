package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import lombok.SneakyThrows;

/**
 * An AsciiDoc document with boxed blocks and the real Pandoc archive produced from its marked DocBook.
 *
 * <p>The DocBook is prepared as a DOCX conversion prepares it, so the boundaries read here are the
 * boundaries the recorded archive was written from.
 *
 * @param root   the temporary repository
 * @param source the shared basename of the source and recorded archive
 */
record BoxFixture(Path root, String source) {

    BoxFixture(Path root) {
        this(root, "example-boxes");
    }

    DocxArchive formatted() {
        Path path = this.archive();
        new DocxFormatting(path, this.boundaries()).applied();
        return DocxArchive.read(path);
    }

    @SneakyThrows
    Path archive() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        String encoded = Files.readString(workspace.carried(this.source() + "-pandoc.docx.b64").value());
        return Files.write(this.root().resolve(this.source() + ".docx"), Base64.getMimeDecoder().decode(encoded));
    }

    List<BoxBoundary> boundaries() {
        return this.docbook().boundaries();
    }

    BoxedDocbook docbook() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        SafePath path = workspace.carried(this.source() + ".adoc");
        return BoxedDocbook.in(
            EmphasizedBlockLabels.applied(
                new DocbookText(
                    new SourceDocument(path),
                    new AdmonitionLabels(new CitationTree(new CitationReading(workspace.parsed(path))))
                ).rendered()
            )
        );
    }
}
