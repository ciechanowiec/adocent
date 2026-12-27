package eu.ciechanowiec.adocent.host.initialization;

/**
 * What adocent is allowed to do with a file of the project repository.
 *
 * <p>The state follows from the path alone, relative to the project repository root, so a file's
 * state never depends on the file's content or on when it was written.
 */
public enum FileState {

    /**
     * Content adocent fixes. Every initialization run overwrites the file with the current
     * initialization resource, so a hand edit does not survive the next run.
     */
    CONTROLLED,

    /**
     * Content the project repository owns after adocent creates it. {@link Initialization} writes the file
     * only when the target path does not exist, so later edits are kept.
     */
    INITIALIZED,

    /**
     * Content the project repository owns after adocent creates it, which {@link Initialization} writes
     * only in a run that also creates the Git repository, and only when the target path does not exist.
     */
    TEMPLATE,

    /**
     * Content the project repository owns, whose effect adocent guards. {@link Initialization} appends
     * lines that bring the effect about when a part of it is missing, and otherwise leaves the file alone.
     */
    GUARDED,

    /**
     * Content the project repository owns entirely. {@link Initialization} neither writes nor deletes it.
     */
    FOREIGN
}
