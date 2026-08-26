package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/*
 * The custom rule API as the carried document states it, read back into the shape the loaded classes
 * are rendered into. A type is one block of lines, its first line opens the declaration and its last
 * closes it, and everything between the two is a member.
 */
record WrittenApi() {

    private static final String DECLARATIONS = "/rule/custom-rule-api.txt";

    private static final String BLOCKS = "\n\n";

    private static final String LINES = "\n";

    private static final String OPENS = " {";

    private static final String CLOSES = "}";

    String text() {
        return new CarriedResource(DECLARATIONS).text().strip();
    }

    Map<String, Set<String>> types() {
        return Arrays.stream(this.text().split(BLOCKS))
            .map(block -> block.split(LINES))
            .collect(Collectors.toUnmodifiableMap(WrittenApi::header, WrittenApi::members));
    }

    private static String header(String... block) {
        String opening = block[0];
        return opening.endsWith(OPENS) ? opening.substring(0, opening.length() - OPENS.length()) : opening;
    }

    private static Set<String> members(String... block) {
        List<String> stated = Arrays.asList(block).subList(1, block.length);
        return stated.stream()
            .filter(line -> !CLOSES.equals(line.strip()))
            .map(line -> new Declaration(line).normalized())
            .collect(Collectors.toUnmodifiableSet());
    }
}
