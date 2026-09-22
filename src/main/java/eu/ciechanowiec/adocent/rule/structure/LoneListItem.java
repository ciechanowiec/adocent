package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
    public List<Finding> findings(Document document) {
        return new ListRuns(document).all().stream().filter(group -> group.items().size() == 1)
            .map(
                group -> Finding.at(
                    group.items().getFirst().item(),
                    ("Single-item list: the `%s` list has one item where a list needs two or more, "
                        + "so write the item as prose")
                        .formatted(group.items().getFirst().item().marker())
                )
            )
            .distinct().toList();
    }
}
