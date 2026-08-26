package eu.ciechanowiec.adocent.rule.structure;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The content of one heading reduced to the wording a reader reads.
 *
 * <p>Two headings are the same heading when a reader cannot tell them apart, and a reader sees
 * neither the attribute reference an author wrote nor the markup that formats a word. The reduction
 * therefore expands every attribute the document declares, drops the markup that carries no wording,
 * and collapses the whitespace that is left. Case survives the reduction, because a reader does see
 * case.
 *
 * @param written    the heading content as its author wrote it
 * @param attributes the attributes the document declares, by name
 */
record HeadingWording(String written, Map<String, String> attributes) {

    private static final Pattern ATTRIBUTE = Pattern.compile("\\{([\\p{Alnum}_][\\p{Alnum}_-]*)}");

    private static final List<Pattern> DROPPED = List.of(
        Pattern.compile("\\[\\[[^]]*]]"),
        Pattern.compile("\\[#[^]]*]"),
        Pattern.compile("[*_`#^~]")
    );

    private static final List<Pattern> KEPT = List.of(
        Pattern.compile("<<[^>,]*,([^>]*)>>"),
        Pattern.compile("<<([^>,]*)>>"),
        Pattern.compile("\\b\\p{Alpha}[\\p{Alnum}+_-]*:[^\\s\\[]*\\[([^]]*)]")
    );

    private static final Pattern SPACES = Pattern.compile("\\s+");

    HeadingWording {
        attributes = Map.copyOf(attributes);
    }

    /**
     * Gives the heading content as two headings are compared by.
     *
     * @return the content with attributes expanded, markup removed and whitespace collapsed
     */
    String normalized() {
        String read = this.expanded();
        for (Pattern shape : KEPT) {
            read = shape.matcher(read).replaceAll(found -> Matcher.quoteReplacement(found.group(1)));
        }
        return SPACES.matcher(dropped(read)).replaceAll(" ").strip();
    }

    /*
     * The markup a heading carries around its words says how the words are shown rather than what
     * they are, so two headings that differ only in it carry the same content.
     */
    private static String dropped(String read) {
        String left = read;
        for (Pattern shape : DROPPED) {
            left = shape.matcher(left).replaceAll("");
        }
        return left;
    }

    private String expanded() {
        return ATTRIBUTE.matcher(this.written()).replaceAll(
            found -> Matcher.quoteReplacement(
                this.attributes().getOrDefault(found.group(1), found.group())
            )
        );
    }
}
