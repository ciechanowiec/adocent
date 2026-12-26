package eu.ciechanowiec.adocent.rule.source.search;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.nio.file.Path;
import java.util.Locale;
import tools.jackson.databind.JsonNode;

/**
 * The kinds of archived source the quote check knows how to read text out of.
 *
 * <p>The filename suffix picks the kind, because an archived source is a copy of a file the author
 * took rather than a format adocent negotiated, and the suffix is the only thing the entry states
 * about how it is written. A suffix no kind claims is read as text, which is what a file with no
 * container around it is.
 *
 * <p>The suffix declarations are read from the same catalog the manual includes.
 */
public enum ArchiveKind {

    /**
     * A page-described document, whose text is read with an external extractor.
     */
    PORTABLE_DOCUMENT,

    /**
     * A word-processed document, whose text is the paragraphs, footnotes and endnotes.
     */
    WORD,

    /**
     * A slide deck, whose text is the paragraphs of the slides and of the presenter notes.
     */
    SLIDES,

    /**
     * A workbook, whose text is its cells in the order of its grid, each as the file stores it.
     */
    SHEET,

    /**
     * An open-format workbook, whose text is its cells in the order of its grid, each as the file
     * shows it.
     */
    OPEN_SHEET,

    /**
     * An open-format document or presentation, whose text is one part of the container.
     */
    OPEN_DOCUMENT,

    /**
     * A page of markup, whose text is what the page shows.
     */
    MARKUP,

    /**
     * A stored message, whose text is the fields that address it and the bodies it carries.
     */
    MAIL,

    /**
     * A picture, whose text is recognized rather than read.
     */
    IMAGE,

    /**
     * Anything else, read as text.
     */
    PLAIN;

    private static final JsonNode CATALOG = new CarriedJson("source-formats").parsed();

    /**
     * Selects the archive reader declared for the filename suffix.
     *
     * @param file the archived file
     * @return its reader, including the declared text fallback
     */
    public static ArchiveKind of(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return CATALOG.get("formats").valueStream()
            .filter(entry -> entry.get("suffixes").valueStream().anyMatch(suffix -> name.endsWith(suffix.asString())))
            .map(entry -> named(entry.get("id").asString())).findFirst()
            .orElseGet(() -> named(CATALOG.get("fallback").asString()));
    }

    private static ArchiveKind named(String name) {
        return valueOf(name.replace('-', '_').toUpperCase(Locale.ROOT));
    }
}
