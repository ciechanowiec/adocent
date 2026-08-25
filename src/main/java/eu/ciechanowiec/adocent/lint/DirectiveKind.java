package eu.ciechanowiec.adocent.lint;

import java.util.Arrays;
import java.util.Optional;

/*
 * The three forms a suppression directive takes. The name each form is written as belongs with the
 * form itself, so that reading a directive and reporting one both use the same text, and so does what
 * the form does to the ranges of a file, so that a fourth form could not be added without saying it.
 */
enum DirectiveKind {

    DISABLE_NEXT_LINE("adocent-disable-next-line") {

        @Override
        void applied(SuppressionRanges ranges, String rule, int line) {
            ranges.covering(rule, line + 1, line + 1);
        }
    },

    DISABLE("adocent-disable") {

        @Override
        void applied(SuppressionRanges ranges, String rule, int line) {
            ranges.opened(rule, line);
        }
    },

    ENABLE("adocent-enable") {

        @Override
        void applied(SuppressionRanges ranges, String rule, int line) {
            ranges.closing(rule, line);
        }
    };

    private final String label;

    DirectiveKind(String label) {
        this.label = label;
    }

    abstract void applied(SuppressionRanges ranges, String rule, int line);

    String label() {
        return this.label;
    }

    static Optional<DirectiveKind> named(String written) {
        return Arrays.stream(values()).filter(kind -> kind.label().equals(written)).findFirst();
    }
}
