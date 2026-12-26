package eu.ciechanowiec.adocent.convert.docx.numbering;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.wordml.EdgeSpacing;
import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Where the layout of a list paragraph is written, over every shape the converter can hand over.
 *
 * <p>The properties of a paragraph are a sequence Word reads in order, so a property written in the
 * wrong place is a document Word refuses to open. The corpus reaches one shape of that sequence, and
 * the readings around it are met here: a paragraph with no properties at all, one whose properties
 * are self-closed, one that already declares its spacing, and one that carries a property the
 * sequence puts last, which is what decides where an indent may still be written.
 */
class ListLayoutTest {

    private static final String OPENING = "<w:p><w:pPr>";

    private static final String NUMBERING = "<w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"3\" /></w:numPr>";

    private static final String TABS = "<w:tabs><w:tab w:val=\"num\" w:pos=\"1000\" /></w:tabs>";

    private static final String INDENT = "<w:ind w:left=\"1000\" w:hanging=\"360\" />";

    private static final String SPACING = "<w:spacing w:after=\"0\" />";

    private static final String ITEM = OPENING + NUMBERING + "</w:pPr><w:r><w:t>Item</w:t></w:r></w:p>";

    private static final String PLAIN = "<w:p><w:r><w:t>Prose</w:t></w:r></w:p>";

    private static final int COLUMN = 1000;

    private static final int GUTTER = 360;

    @Test
    void writesThePropertiesOfAnEmptyParagraphThatDeclaresNone() {
        assertEquals(
            "<w:p w:rsidR=\"00A\" ><w:pPr><w:spacing w:after=\"0\" /></w:pPr></w:p>",
            EdgeSpacing.set("<w:p w:rsidR=\"00A\" />", "after", "0")
        );
    }

    @Test
    void writesThePropertiesOfAParagraphThatDeclaresNone() {
        assertEquals(
            OPENING + SPACING + "</w:pPr><w:r><w:t>Prose</w:t></w:r></w:p>",
            EdgeSpacing.set(PLAIN, "after", "0")
        );
    }

    @Test
    void writesThePropertiesOfAParagraphWhoseOwnAreSelfClosed() {
        assertEquals(
            OPENING + SPACING + "</w:pPr><w:pPr /><w:r /></w:p>",
            EdgeSpacing.set("<w:p><w:pPr /><w:r /></w:p>", "after", "0")
        );
    }

    @Test
    void writesTheEdgeOverTheOneTheParagraphAlreadyDeclares() {
        assertEquals(
            OPENING + "<w:spacing w:before=\"0\" w:after=\"50\" /></w:pPr></w:p>",
            EdgeSpacing.set(
                OPENING + "<w:spacing w:before=\"100\" w:after=\"50\" /></w:pPr></w:p>", "before", "0"
            )
        );
    }

    @Test
    void writesTheEdgeBesideTheOtherTheParagraphAlreadyDeclares() {
        assertEquals(
            OPENING + "<w:spacing w:before=\"100\" w:after=\"0\" /></w:pPr></w:p>",
            EdgeSpacing.set(OPENING + "<w:spacing w:before=\"100\" /></w:pPr></w:p>", "after", "0")
        );
    }

    @Test
    void writesTheEdgeOfAListItemBehindTheNumberItNames() {
        assertEquals(
            OPENING + NUMBERING + SPACING + "</w:pPr><w:r><w:t>Item</w:t></w:r></w:p>",
            EdgeSpacing.set(ITEM, "after", "0")
        );
    }

    @Test
    void indentsNoContinuationOfAParagraphThatDeclaresNoProperties() {
        assertEquals(PLAIN, DirectListLayout.continued(PLAIN, COLUMN));
    }

    @Test
    void indentsAContinuationAheadOfThePropertyItsSequencePutsLast() {
        assertEquals(
            OPENING + "<w:ind w:left=\"1000\" /><w:jc w:val=\"both\" /></w:pPr></w:p>",
            DirectListLayout.continued(
                OPENING + NUMBERING + "<w:ind w:left=\"720\" /><w:jc w:val=\"both\" /></w:pPr></w:p>",
                COLUMN
            )
        );
    }

    @Test
    void indentsAContinuationThatCarriesNoPropertyItsSequencePutsLast() {
        assertEquals(
            OPENING + "<w:ind w:left=\"1000\" /></w:pPr><w:r><w:t>Item</w:t></w:r></w:p>",
            DirectListLayout.continued(ITEM, COLUMN)
        );
    }

    @Test
    void numbersNoParagraphThatDeclaresNoProperties() {
        assertEquals(PLAIN, DirectListLayout.numbered(PLAIN, COLUMN, GUTTER));
    }

    @Test
    void numbersNoParagraphThatNamesNoList() {
        assertEquals(
            OPENING + SPACING + "</w:pPr></w:p>",
            DirectListLayout.numbered(OPENING + SPACING + "</w:pPr></w:p>", COLUMN, GUTTER)
        );
    }

    @Test
    void numbersAnItemBehindTheSpacingItAlreadyDeclares() {
        assertEquals(
            OPENING + NUMBERING + TABS + SPACING + INDENT + "</w:pPr></w:p>",
            DirectListLayout.numbered(
                OPENING + NUMBERING + SPACING + "</w:pPr></w:p>", COLUMN, GUTTER
            )
        );
    }

    @Test
    void numbersAnItemBehindItsOwnTabsWhereItDeclaresNoSpacing() {
        assertEquals(
            OPENING + NUMBERING + TABS + INDENT + "</w:pPr><w:r><w:t>Item</w:t></w:r></w:p>",
            DirectListLayout.numbered(ITEM, COLUMN, GUTTER)
        );
    }

    @Test
    void readsNoPropertiesOffAParagraphThatDeclaresNone() {
        assertEquals(Optional.empty(), ParagraphProperties.in(PLAIN));
    }

    @Test
    void opensNoPropertiesOfAParagraphThatDeclaresNone() {
        assertEquals(PLAIN, ParagraphProperties.opening(PLAIN, SPACING));
    }

    @Test
    void opensThePropertiesOfAParagraphThatNamesNoStyle() {
        assertEquals(
            OPENING + SPACING + NUMBERING + "</w:pPr><w:r><w:t>Item</w:t></w:r></w:p>",
            ParagraphProperties.opening(ITEM, SPACING)
        );
    }
}
