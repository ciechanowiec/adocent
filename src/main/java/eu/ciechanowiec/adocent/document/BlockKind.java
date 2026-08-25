package eu.ciechanowiec.adocent.document;

/**
 * The kind of a verbatim block the document holds.
 *
 * <p>The two kinds are told apart because the rules treat them differently: a literal block is read
 * as a diagram, while a listing block is exempt from the diagram rules and carries code instead.
 */
public enum BlockKind {

    /**
     * A block delimited by four hyphens, which carries source code or a command.
     */
    LISTING,

    /**
     * A block delimited by four dots or written as an indented paragraph, which carries a diagram.
     */
    LITERAL
}
