package eu.ciechanowiec.adocent.rule.source.git;

/**
 * What version control says about the document being checked.
 *
 * <p>A document is committed when its root and included dependencies match the assessed commit
 * without staged changes. This is local version-control evidence, not publication. Uncommitted
 * dependencies retain the draft warning even when a clean wrapper includes them.
 */
public enum GitMode {

    /**
     * All document dependencies match the fixed commit without staged changes.
     */
    PINNED,

    /**
     * The document sits in a repository, untracked or with uncommitted bytes.
     */
    DRAFT,

    /**
     * The document declares no archived entries to assess.
     */
    NONE
}
