package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;

/**
 * About how many pages a document takes once printed, as the A4 PDF a conversion writes.
 *
 * <p>Converting is far too slow to run for a figure a lint run states in passing, so the pages are
 * estimated from the sources instead. Every paragraph, list item, heading, listing, table, example
 * block and field list is given the height the bundled PDF theme lays it out at, and the heights are
 * summed and divided into pages. The heights were calibrated against documents converted with that
 * theme, and the estimate lands within about a tenth of the real count on them. A document with
 * images, a custom theme or unusual page breaks can land further off, which is why the figure is
 * stated as an approximation.
 *
 * @param count the estimated number of pages, at least one
 */
public record PrintedPages(int count) {

    /**
     * Estimates the pages of one document.
     *
     * @param source the expanded sources of the document
     * @return the estimated number of pages, at least one
     */
    public static PrintedPages of(DocumentSource source) {
        double pages = new PageLayout(source.lines().stream().map(SourceLine::text).toList()).pages();
        return new PrintedPages(Math.max(1, (int) Math.round(pages)));
    }
}
