package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import lombok.SneakyThrows;

/**
 * An AsciiDoc example document and the real Pandoc archive produced from its marked DocBook.
 *
 * @param root   the temporary repository
 * @param source the shared basename of the source and recorded archive
 */
record ExampleFixture(Path root, String source) {

    ExampleFixture(Path root) {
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

    List<ExampleBoundary> boundaries() {
        ConvertWorkspace workspace = ConvertWorkspace.at(this.root());
        SafePath path = workspace.carried(this.source() + ".adoc");
        return ExampleDocbook.in(
            new DocbookText(
                new SourceDocument(path), new CitationTree(new CitationReading(workspace.parsed(path)))
            ).rendered()
        ).boundaries();
    }
}
