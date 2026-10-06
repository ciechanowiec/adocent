package eu.ciechanowiec.adocent.rule.markup;

/**
 * An explicit name introduced at an authored inline anchor, without an adequacy verdict.
 *
 * @param identifier       the exact declared anchor
 * @param name             the visible canonical name
 * @param passage          the native paragraph owning this definition occurrence
 * @param ambiguousInitial whether a sentence-initial capital has both ordinary and proper readings
 */
record DefinitionTerm(String identifier, String name, DefinitionPassage passage, boolean ambiguousInitial) {
}
