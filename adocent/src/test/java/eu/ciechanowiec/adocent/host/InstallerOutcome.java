package eu.ciechanowiec.adocent.host;

/*
 * Everything one run of the installer left behind on the streams it was given.
 *
 * The two streams are kept apart rather than merged, because the installer reports what it is doing on
 * one and says why it refused on the other, and a test that could not tell them apart could not tell a
 * refusal from a remark.
 */
record InstallerOutcome(int code, String output, String diagnostics) {

    /**
     * Whether the run ended the way a completed installation ends.
     *
     * @return {@code true} when the run reported success
     */
    boolean completed() {
        return this.code() == 0;
    }
}
