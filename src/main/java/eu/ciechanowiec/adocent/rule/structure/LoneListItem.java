package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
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
    public List<Finding> findings(ParsedDocument parsed) {
        return new ListRuns(parsed).all().stream().filter(group -> group.items().size() == 1)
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
