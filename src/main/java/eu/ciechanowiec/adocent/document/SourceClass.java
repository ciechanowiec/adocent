package eu.ciechanowiec.adocent.document;

/**
 * The class of a bibliography entry, as the fields of the entry state it.
 *
 * <p>The class follows from which fields the entry carries rather than from anything the author
 * declares, so an entry that carries the fields of two classes or of none is left unclassified and a
 * rule can object to it.
 */
public enum SourceClass {

    /**
     * A source archived as a file, which carries an archive path and a checksum.
     */
    ARCHIVED_FILE,

    /**
     * A source read on the web, which carries an address and the date it was read.
     */
    WEB_SOURCE,

    /**
     * A source obtained by asking somebody, which carries the request and its author.
     */
    REQUEST,

    /**
     * A source that cannot be archived, which states so.
     */
    NOT_ARCHIVABLE,

    /**
     * An entry whose fields match no class, or match more than one.
     */
    UNCLASSIFIED
}
