package eu.ciechanowiec.adocent.lexicon;

/**
 * One supported lexical pairing in an English action construction.
 *
 * @param verb the inflected action verb
 * @param noun the action noun and its complements
 */
public record ActionWording(VerbForms verb, ActionNoun noun) {
}
