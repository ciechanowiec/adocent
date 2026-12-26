package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a native sibling group containing one authored item.
 */
record LoneListItem() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("LoneListItem");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new ListRuns(parsed).all().stream().filter(group -> group.items().size() == 1)
            .map(
                group -> Finding.at(
                    group.items().getFirst().item(),
                    WordingCatalog.carried().formatted(
                        StructureListMessage.LONE_ITEM, parsed.document().language(),
                        group.items().getFirst().item().marker()
                    )
                )
            ).distinct().toList();
    }
}
