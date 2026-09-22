package eu.ciechanowiec.adocent.api;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
 * @param sourceRecords assessed bibliography ownership, absent for a legacy unassessed reading
 * @param headings      assessed native headings, absent for a legacy unassessed reading
 */
public record DocumentReading(
    Map<String, String> attributes,
    List<Path> includedFiles,
    List<RenderDiagnostic> diagnostics,
    Optional<List<SourceRecord>> sourceRecords,
    Optional<List<ParsedHeading>> headings
) {

    /**
     * Copies everything given so that the reading stays the reading that produced it.
     */
    public DocumentReading {
        attributes = Map.copyOf(attributes);
        includedFiles = List.copyOf(includedFiles);
        diagnostics = List.copyOf(diagnostics);
        sourceRecords = sourceRecords.map(List::copyOf);
        headings = headings.map(List::copyOf);
    }

    /**
     * Preserves construction of a reading without native bibliography ownership facts.
     *
     * @param attributes    resolved document attributes
     * @param includedFiles included source paths
     * @param diagnostics   expansion and rendering diagnostics
     */
    public DocumentReading(
        Map<String, String> attributes, List<Path> includedFiles, List<RenderDiagnostic> diagnostics
    ) {
        this(attributes, includedFiles, diagnostics, Optional.empty(), Optional.empty());
    }

    /**
     * Preserves a reading that assessed source records before native headings were retained.
     *
     * @param attributes    resolved document attributes
     * @param includedFiles included source paths
     * @param diagnostics   expansion and rendering diagnostics
     * @param sourceRecords the assessed bibliography records
     */
    public DocumentReading(
        Map<String, String> attributes, List<Path> includedFiles, List<RenderDiagnostic> diagnostics,
        Optional<List<SourceRecord>> sourceRecords
    ) {
        this(attributes, includedFiles, diagnostics, sourceRecords, Optional.empty());
    }
}
