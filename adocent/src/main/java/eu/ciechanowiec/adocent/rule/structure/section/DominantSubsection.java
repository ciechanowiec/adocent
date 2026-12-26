package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a subsection that outweighs its siblings so far that it, rather than its parent, is the
 * topic the parent is about.
 *
 * <p>Sections differ in size for good reasons, so the rule judges only an imbalance that every
 * reading of the outline agrees on, and each condition below leaves out one shape that is legitimate:
 *
 * <ul>
 * <li>The parent holds three subsections or more, because two subsections of unequal size are one
 * comparison rather than an imbalance.</li>
 * <li>The largest subsection holds more than the configured ratio times the words of the next
 * largest. The next largest is compared rather than the smallest, so a short overview or a list of
 * terms beside it decides nothing.</li>
 * <li>A subsection that holds no prose yet is left out of that comparison, so an outline whose
 * remaining sections are still empty is not judged until they are written. Two or more subsections
 * must hold prose for there to be a comparison.</li>
 * <li>The largest subsection holds at least twice the section body cap, so a small section is
 * never judged by its proportions.</li>
 * <li>The largest subsection holds subsections of its own, so raising them a level is always a
 * repair that is available.</li>
 * </ul>
 *
 * <p>The top-level sections of the document are compared with each other as the subsections of the
 * document. Each section is weighed with everything nested in it, as {@link SectionWeights} reads it,
 * and a group holding a section that cannot be weighed is not judged. The finding stands at the
 * heading of the largest subsection.
 *
 * @param configuration the effective configuration of the run, which carries the ratio and the section
 *                      body cap
 */
record DominantSubsection(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final int MINIMUM_SIBLINGS = 3;

    private static final int MINIMUM_WEIGHED = 2;

    private static final int FLOOR_BODIES = 2;

    @Override
    public RuleId id() {
        return StructureReading.rule("DominantSubsection");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Limits limits = new Limits(new ConfiguredSetting(this.configuration(), this.id()).value(), this.floor());
        SectionWeights weights = SectionWeights.of(parsed);
        Language language = parsed.document().language();
        return groups(parsed).stream()
            .map(siblings -> dominant(siblings, weights, limits))
            .flatMap(Optional::stream)
            .map(found -> found.finding(limits.ratio(), language))
            .toList();
    }

    /*
     * The fewest words a subsection holds before its proportions are judged, which follows the section
     * body cap, so a writer who tightens that cap is held to proportions sooner too.
     */
    private long floor() {
        int cap = new ConfiguredSetting(this.configuration(), StructureReading.rule("SectionBodyLength")).value();
        return (long) FLOOR_BODIES * cap;
    }

    /*
     * The top-level sections of the document, followed by the subsections of every section, in the
     * order the document writes their parents.
     */
    private static List<List<Section>> groups(ParsedDocument parsed) {
        List<List<Section>> found = new ArrayList<>();
        found.add(parsed.document().body().sections());
        parsed.document().sections().forEach(section -> found.add(section.subsections()));
        return List.copyOf(found);
    }

    private static Optional<Weighed> dominant(List<Section> siblings, SectionWeights weights, Limits limits) {
        List<Optional<Long>> measured = siblings.stream().map(weights::weight).toList();
        if (siblings.size() < MINIMUM_SIBLINGS || measured.stream().anyMatch(Optional::isEmpty)) {
            return Optional.empty();
        }
        List<Weighed> written = new ArrayList<>(siblings.size());
        for (int at = 0; at < siblings.size(); at += 1) {
            written.add(new Weighed(siblings.get(at), measured.get(at).orElseThrow(), 0));
        }
        List<Weighed> ordered = written.stream()
            .filter(weighed -> weighed.words() > 0)
            .sorted(Comparator.comparingLong(Weighed::words).reversed())
            .toList();
        return Optional.of(ordered)
            .filter(found -> found.size() >= MINIMUM_WEIGHED)
            .map(found -> found.getFirst().against(found.get(1).words()))
            .filter(limits::exceeded);
    }

    /**
     * The two figures one group of siblings is judged against.
     *
     * @param ratio the ratio of the largest subsection to the next largest that the rule accepts
     * @param floor the fewest words a subsection holds before its proportions are judged
     */
    private record Limits(int ratio, long floor) {

        boolean exceeded(Weighed largest) {
            return largest.words() >= this.floor()
                && largest.words() > this.ratio() * largest.next()
                && !largest.section().subsections().isEmpty();
        }
    }

    /**
     * One subsection together with its words and the words of the next largest of its siblings.
     *
     * @param section the subsection
     * @param words   the words it holds, its own subsections included
     * @param next    the words of the largest of its siblings, or zero before they are compared
     */
    private record Weighed(Section section, long words, long next) {

        Weighed against(long sibling) {
            return new Weighed(this.section(), this.words(), sibling);
        }

        Finding finding(int ratio, Language language) {
            return Finding.at(
                this.section(), WordingCatalog.carried().formatted(
                    StructureHeadingMessage.DOMINANT_SUBSECTION, language, this.words(), ratio, this.next()
                )
            );
        }
    }
}
