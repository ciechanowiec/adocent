package eu.ciechanowiec.adocent.notation;

/**
 * A court's abbreviation and the full name it stands for, as in {@code SN} for the Supreme Court.
 *
 * @param abbreviation the uppercase abbreviation
 * @param name         the court's full name in its nominative form
 */
public record CourtAbbreviation(String abbreviation, String name) {
}
