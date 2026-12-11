package eu.ciechanowiec.adocent.cli.structure;

import java.util.List;

/**
 * The finding a source-syntax mutation is expected to raise in a complete normal run.
 *
 * @param message the complete finding message
 * @param offset  the finding's line relative to the block's first content line
 * @param rules   every rule the complete run reports, in the order it reports them
 */
record SyntaxExpectation(String message, int offset, List<String> rules) {

    /**
     * Copies the rules so that the expectation stays the one it was stated as.
     */
    SyntaxExpectation {
        rules = List.copyOf(rules);
    }
}
