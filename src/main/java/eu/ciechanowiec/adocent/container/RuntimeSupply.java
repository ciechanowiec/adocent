package eu.ciechanowiec.adocent.container;

/**
 * One thing a command can need from where it runs that the host account does not already have.
 *
 * <p>A container run supplies every one of these, and the host the installer sets up supplies none of
 * them, which is why every command that needs one is handed to the runtime image today. Naming them
 * one by one is what lets a command state what it needs rather than merely that it belongs inside,
 * so that a copy of adocent that comes to supply some of them can perform a command needing no more
 * than those where it already is.
 *
 * <p>Git and a Java runtime are not among them, because the specification asks the host account for
 * both before any project command runs.
 */
public enum RuntimeSupply {

    /**
     * The libraries the shaded JAR leaves out: the AsciiDoc parser with its PDF backend, the grammar
     * engine with its language models, and the runtime that executes the recognition models.
     */
    DOCUMENT_LIBRARIES,

    /**
     * The recognition models a picture of text is read with, verified against the digests the build
     * recorded.
     */
    RECOGNITION_MODELS,

    /**
     * The tool that renders the pages of an archived page-described source as pictures, so that a
     * source carrying no text layer can be recognized. The text layer itself is read by a library.
     */
    SOURCE_TOOLS,

    /**
     * The tools a conversion finishes an export with, and the fonts the PDF backend sets type in.
     */
    CONVERSION_TOOLS,

    /**
     * A run that reaches no network and sees no file outside the repository it was started for.
     *
     * <p>A container gives this by how it is started rather than by anything it carries. A copy of
     * adocent that supplies the rest of a command's needs on the host still performs the command in a
     * container until it can give this as well, because the specification states that the
     * document-processing tools run without network access.
     */
    ISOLATION
}
