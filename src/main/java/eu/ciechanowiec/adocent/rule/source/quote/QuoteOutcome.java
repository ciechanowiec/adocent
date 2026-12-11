package eu.ciechanowiec.adocent.rule.source.quote;

/**
 * What came of searching an archived source for a quote taken from it.
 *
 * <p>The five outcomes are what the rules about quotes are for. A quote that is there is
 * nothing anyone needs to hear about. A quote that is not there in text read straight out of the
 * source is support that has broken since the claim was written, unless it is there once its own
 * mark of an omission is read as one, in which case only the mark has to change. A quote in a source
 * no text came out of, and a quote missing from text recognized in a picture or in the rendered pages of a
 * document, are both readings the author has to make by eye, and they are kept apart because one says the search never
 * ran and the other says it
 * ran over evidence that drops characters.
 */
public enum QuoteOutcome {

    /**
     * The quote is in the text of the source.
     */
    VERIFIED,

    /**
     * The quote is not in text read straight out of the source.
     */
    MISSING,

    /**
     * The quote is in text read straight out of the source only once a mark other than {@code [...]}
     * is read as an omission.
     */
    MISMARKED,

    /**
     * No text came out of the source at all.
     */
    UNREADABLE,

    /**
     * The quote is not in the text recognized in a picture or in rendered pages.
     */
    UNRECOGNIZED
}
