package eu.ciechanowiec.adocent.rule.source;

import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The kinds of archived source the quote check knows how to read text out of.
 *
 * <p>The filename suffix picks the kind, because an archived source is a copy of a file the author
 * took rather than a format adocent negotiated, and the suffix is the only thing the entry states
 * about how it is written. A suffix no kind claims is read as text, which is what a file with no
 * container around it is.
 *
 * <p>The suffixes of a kind are held as one string rather than as a list, because a list is a
 * mutable type even when the list itself cannot be changed, and an enum carries only immutable
 * ones.
 */
enum ArchiveKind {

    /**
     * A page-described document, whose text is read with an external extractor.
     */
    PORTABLE_DOCUMENT(".pdf"),

    /**
     * A word-processed document, whose text is the paragraphs, footnotes and endnotes.
     */
    WORD(".docx"),

    /**
     * A slide deck, whose text is the paragraphs of the slides and of the presenter notes.
     */
    SLIDES(".pptx"),

    /**
     * A workbook, whose text is its cells in the order of its grid, each as the file stores it.
     */
    SHEET(".xlsx"),

    /**
     * An open-format workbook, whose text is its cells in the order of its grid, each as the file
     * shows it.
     */
    OPEN_SHEET(".ods"),

    /**
     * An open-format document or presentation, whose text is one part of the container.
     */
    OPEN_DOCUMENT(".odt", ".odp"),

    /**
     * A page of markup, whose text is what the page shows.
     */
    MARKUP(".html", ".htm", ".xhtml"),

    /**
     * A stored message, whose text is the fields that address it and the bodies it carries.
     */
    MAIL(".eml"),

    /**
     * A picture, whose text is recognized rather than read.
     */
    IMAGE(".png", ".jpg", ".jpeg", ".tif", ".tiff", ".bmp", ".gif", ".webp"),

    /**
     * Anything else, read as text.
     */
    PLAIN("");

    private static final String SEPARATOR = " ";

    private final String suffixes;

    ArchiveKind(String... suffixes) {
        this.suffixes = String.join(SEPARATOR, suffixes);
    }

    /**
     * Says which kind a file is, by the suffix of its name.
     *
     * @param file the file to read the kind of
     * @return the kind that claims the suffix, or the plain kind when none does
     */
    static ArchiveKind of(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return Stream.of(values())
            .filter(kind -> kind.claims(name))
            .findFirst()
            .orElse(PLAIN);
    }

    /*
     * The plain kind carries the empty suffix, which every name ends with, so it claims whatever
     * reaches it. It is declared last, so a kind naming a real suffix is always found before it.
     */
    private boolean claims(String name) {
        return Stream.of(this.suffixes.split(SEPARATOR)).anyMatch(name::endsWith);
    }
}
