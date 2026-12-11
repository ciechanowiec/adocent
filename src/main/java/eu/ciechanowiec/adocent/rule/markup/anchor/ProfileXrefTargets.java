package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.expansion.ConditionalReach;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ReferenceDocument;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Rejects a cross-reference whose anchor the conditionals of the document remove under one conversion
 * profile.
 *
 * <p>A profile output holds only what the conditionals keep under the attributes of the profile, so
 * a reference the profile keeps can point at an anchor the profile leaves out. The output then
 * carries a link that goes nowhere, while the document read without the profile resolves it. Which
 * lines a profile keeps is asked of a parse with the attributes of the profile set, and the anchors
 * and headings of the document are then the ones declared on kept lines.
 *
 * <p>Only a reference that resolves without the profile is read, because a reference resolving
 * nowhere is the defect {@link XrefTargets} reports, and one defect is reported once rather than once
 * more for every profile. The finding is raised under the identifier of that rule, since what the
 * reader meets is the same link to nowhere.
 *
 * @param profile    the name the profile is declared under
 * @param attributes the attributes the profile sets
 */
public record ProfileXrefTargets(String profile, Map<String, String> attributes) {

    /**
     * Copies the attributes so that the check states the profile it was made for.
     */
    public ProfileXrefTargets {
        attributes = Map.copyOf(attributes);
    }

    /**
     * Gives the rule the findings are raised under.
     *
     * @return the identifier of the rule rejecting a cross-reference to an undeclared anchor
     */
    public static RuleId id() {
        return new XrefTargets().id();
    }

    /**
     * Reads the document under the profile.
     *
     * @param parsed the document read without any profile
     * @return a finding for every reference the profile keeps whose anchor the profile removes
     */
    public List<Finding> findings(ParsedDocument parsed) {
        ConditionalReach reach = ConditionalReach.of(parsed.document().source(), this.attributes());
        ReferenceTargets whole = new ReferenceTargets(parsed);
        ReferenceTargets kept = new ReferenceTargets(parsed, kept(whole.current(), reach));
        return MarkupReferences.of(parsed).all()
            .stream()
            .filter(reference -> reach.reaches(reference.position() + 1))
            .filter(reference -> whole.resolve(reference.occurrence()).isPresent())
            .filter(reference -> kept.resolve(reference.occurrence()).isEmpty())
            .map(reference -> this.finding(reference, parsed.document().language()))
            .toList();
    }

    private static ReferenceDocument kept(ReferenceDocument whole, ConditionalReach reach) {
        return new ReferenceDocument(
            whole.input(),
            whole.headings().stream().filter(heading -> reach.reaches(heading.position())).toList(),
            whole.anchors().stream().filter(anchor -> reach.reaches(anchor.span())).toList()
        );
    }

    private Finding finding(ReferenceMark reference, Language language) {
        return new Finding(
            reference.span(),
            WordingCatalog.carried().formatted(
                MarkupMessage.PROFILE_TARGET, language, this.profile(), reference.target()
            ),
            Optional.empty()
        );
    }
}
