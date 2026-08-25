package eu.ciechanowiec.adocent.document;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * What reading one document produced besides the document itself.
 *
 * <p>Expanding the includes and parsing the result both say something about the document that is not
 * a part of what the document says: which attributes were resolved, which files were pulled in, and
 * what either step complained about. All three are kept together, so a rule that reports on the
 * reading rather than on the wording has one place to read them from.
 *
 * @param attributes    the document attributes as the parse resolved them
 * @param includedFiles the files the document includes, relative to the root of the project repository
 * @param diagnostics   what expanding and parsing the document complained about
 */
public record DocumentReading(
    Map<String, String> attributes,
    List<Path> includedFiles,
    List<RenderDiagnostic> diagnostics
) {

    /**
     * Copies everything given so that the reading stays the reading that produced it.
     */
    public DocumentReading {
        attributes = Map.copyOf(attributes);
        includedFiles = List.copyOf(includedFiles);
        diagnostics = List.copyOf(diagnostics);
    }
}
