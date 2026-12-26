package eu.ciechanowiec.adocent.rule.source.git;

/**
 * Independent raw-byte and staged-change evidence for a committed path.
 *
 * @param bytes  the comparison with the raw committed blob
 * @param staged whether the index differs from that same commit
 */
record GitFileState(GitBytes bytes, boolean staged) {

    static final GitFileState ABSENT = new GitFileState(GitBytes.DIFFERENT, false);

    boolean pinned() {
        return this.bytes() == GitBytes.SAME && !this.staged();
    }

    boolean unpinned() {
        return this.bytes() == GitBytes.DIFFERENT || this.staged();
    }
}
