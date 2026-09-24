package eu.ciechanowiec.adocent.cli;

/**
 * The finding a source-syntax mutation is expected to raise in a complete normal run.
 *
 * @param message the complete finding message
 * @param offset  the finding's line relative to the block's first content line
 */
record SyntaxExpectation(String message, int offset) {
}
