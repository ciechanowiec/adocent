package eu.ciechanowiec.adocent.rule.source;

/**
 * What version control says about the document being checked.
 *
 * <p>Pinning the archived sources is finished by the commit that publishes the document, so what
 * adocent should say about an unpinned source depends on whether the document itself is published
 * yet. A document that is committed and unchanged is published, and its sources have to be pinned
 * too. A document that is not is still being written, and is told what remains rather than stopped.
 * A document outside version control has nothing to pin against at all.
 */
enum GitMode {

    /**
     * The document is tracked and carries no uncommitted bytes.
     */
    PINNED,

    /**
     * The document sits in a repository, untracked or with uncommitted bytes.
     */
    DRAFT,

    /**
     * The document sits outside any repository.
     */
    NONE
}
