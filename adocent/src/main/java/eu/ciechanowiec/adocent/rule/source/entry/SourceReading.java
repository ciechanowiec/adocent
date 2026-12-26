package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * One document and the project around it, as every source rule reads them.
 *
 * <p>A source rule reads two things the other rules never touch. The fields of an entry are read as
 * the lines they are written on rather than as the map the parsed entry keeps them in, because a
 * rule that objects to a field places its finding at that field. The archived file an entry names is
 * resolved against the project root, because the archive is a place in the project rather than a
 * place in the document, and it is resolved through the repository, so that a path leaving the
 * project or passing through a symbolic link reaches nothing. The normalized relative path must
 * also name a regular file strictly inside the canonical source archive.
 *
 * @param parsed     the parsed document to read the sources of
 * @param repository the project the archived sources are kept in
 */
public record SourceReading(ParsedDocument parsed, ProjectRepository repository) {

    /**
     * The field an entry of the archived file class names its archived copy in.
     */
    public static final SourceFieldName ARCHIVE = AccessField.ARCHIVED_AS;

    private static final Path SOURCES = Path.of(".adocent", "resources", "sources");

    private static final String GROUP = "Source";

    private static final char MONOSPACE = '`';

    /*
     * The two angle brackets that open a reference and the two that close it, which the reference
     * itself does not carry but the written item does.
     */
    private static final int MARKS = 4;

    /**
     * Names one rule of the source group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    public static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives every bibliography entry the document writes.
     *
     * @return the entries, in the order they are written
     */
    public List<BibliographyEntry> entries() {
        return this.document().markup().bibliography();
    }

    /**
     * Gives every entry that names a file archived beside the document.
     *
     * @return the entries whose fields put them in the archived file class
     */
    public List<BibliographyEntry> archived() {
        return this.entries()
            .stream()
            .filter(
                entry -> new EntrySchema(entry).reachable().map(SourceClasses::kind).stream()
                    .anyMatch(kind -> kind == SourceClass.ARCHIVED_FILE)
            ).toList();
    }

    /**
     * Gives the fields of an entry, each with the line it is written on and repetitions left out.
     *
     * @param entry the entry to read the fields of
     * @return the fields, in the order they are written
     */
    public List<SourceField> written(BibliographyEntry entry) {
        return SourceDateFields.fields(this.parsed(), entry);
    }

    /**
     * Resolves the file an entry names to a readable place in the project.
     *
     * @param entry the entry to resolve the archived file of
     * @return the path, or nothing when the entry names none or names one nothing can be read at
     */
    public Optional<Path> file(BibliographyEntry entry) {
        return this.named(entry)
            .flatMap(SourceReading::relative)
            .map(this.repository().root()::resolve)
            .flatMap(this.repository()::verified)
            .map(SafePath::value)
            .filter(path -> path.startsWith(this.repository().root().resolve(SOURCES)))
            .filter(path -> !path.equals(this.repository().root().resolve(SOURCES)))
            .filter(Files::isRegularFile);
    }

    private static Optional<Path> relative(String written) {
        try {
            return Optional.of(Path.of(written)).filter(path -> !path.isAbsolute());
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }

    /**
     * Gives the archive path an entry names, as the entry writes it.
     *
     * @param entry the entry to read the path of
     * @return the path without the marks that keep it monospaced, when the entry names one
     */
    public Optional<String> named(BibliographyEntry entry) {
        return Optional.ofNullable(entry.fields().get(ARCHIVE)).map(SourceReading::bare);
    }

    /**
     * Raises a finding placed at a field of an entry, or at the entry when it writes no such field.
     *
     * @param entry   the entry the finding is about
     * @param key     the label of the field to place the finding at
     * @param message what the rule objects to
     * @return the finding
     */
    public Finding found(BibliographyEntry entry, SourceFieldName key, String message) {
        return this.written(entry)
            .stream()
            .filter(field -> field.name().filter(key::equals).isPresent())
            .map(field -> Finding.at(field.line(), message))
            .findFirst()
            .orElseGet(() -> Finding.at(entry, message));
    }

    /**
     * Raises a finding placed at the reference one source item of a citation footnote opens with.
     *
     * @param footnote the footnote the item was written in
     * @param item     the item whose reference the finding is about
     * @param message  what the rule objects to
     * @return the finding, placed at the reference, or at the macro when the item writes none
     */
    public static Finding found(CitedFootnote footnote, CitedItem item, String message) {
        int length = item.reference().map(anchor -> MARKS + anchor.length()).orElse(1);
        return footnote.found(message, item.offset(), length);
    }

    private static String bare(String written) {
        String value = written.strip();
        String opened = value.isEmpty() || value.charAt(0) != MONOSPACE ? value : value.substring(1);
        return opened.isEmpty() || opened.charAt(opened.length() - 1) != MONOSPACE
            ? opened
            : opened.substring(0, opened.length() - 1);
    }

    /**
     * Words the name of a source field in the language of the document.
     *
     * @param key the field
     * @return the label of the field
     */
    public String label(SourceFieldName key) {
        return WordingCatalog.carried().text(key, this.document().language());
    }

    /**
     * Gives the document the bibliography belongs to.
     *
     * @return the document
     */
    public Document document() {
        return this.parsed().document();
    }
}
