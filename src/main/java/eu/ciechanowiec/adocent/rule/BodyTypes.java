package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.BlockKind;
import eu.ciechanowiec.adocent.api.ListItem;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.Section;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.TableCell;
import java.util.List;

/**
 * The parts a document body holds, from the widest of them down to the narrowest.
 */
record BodyTypes() {

    List<Class<?>> types() {
        return List.of(
            Section.class,
            Paragraph.class,
            Sentence.class,
            ListItem.class,
            Block.class,
            BlockKind.class,
            TableCell.class
        );
    }
}
