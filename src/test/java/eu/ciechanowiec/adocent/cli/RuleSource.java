package eu.ciechanowiec.adocent.cli;

record RuleSource(String name, String languages, String body) {

    private static final String BOTH = "Language.ENGLISH, Language.POLISH";

    static RuleSource flagging(String name, String word) {
        return new RuleSource(name, BOTH, flagged(word));
    }

    static RuleSource englishOnly(String name, String word) {
        return new RuleSource(name, "Language.ENGLISH", flagged(word));
    }

    static RuleSource throwing(String name) {
        return new RuleSource(name, BOTH, "throw new IllegalStateException(\"broken rule\");");
    }

    static RuleSource silent(String name) {
        return new RuleSource(name, BOTH, "return List.of();");
    }

    private static String flagged(String word) {
        return """
            return document.sentences().stream()
                        .filter(sentence -> sentence.text().contains("%s"))
                        .map(sentence -> Finding.at(sentence, "Avoid '%s'."))
                        .toList();"""
            .formatted(word, word);
    }

    String text() {
        return """
            import eu.ciechanowiec.adocent.api.Document;
            import eu.ciechanowiec.adocent.api.Finding;
            import eu.ciechanowiec.adocent.api.Language;
            import eu.ciechanowiec.adocent.api.Rule;
            import eu.ciechanowiec.adocent.api.RuleDescriptor;
            import eu.ciechanowiec.adocent.api.RuleId;
            import java.util.List;
            import java.util.Set;

            public final class %s implements Rule {

                @Override
                public RuleDescriptor descriptor() {
                    return new RuleDescriptor(
                        RuleId.of("Project", "%s"),
                        Set.of(%s),
                        "Flags a word.",
                        "The word is wrong.",
                        "the word"
                    );
                }

                @Override
                public List<Finding> check(Document document) {
                    %s
                }
            }
            """.formatted(this.name(), this.name(), this.languages(), this.body());
    }
}
