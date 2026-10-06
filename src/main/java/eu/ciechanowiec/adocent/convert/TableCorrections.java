package eu.ciechanowiec.adocent.convert;

import java.util.List;

/**
 * Everything corrected about the tables of a converted DOCX, in the order it is corrected.
 *
 * <p>The order carries meaning. Captions read the table's indent before fitting adds its cell margin.
 * A table is fitted to the page before anything is said about the air
 * around it, and the record of a source is made to recede before the air around a record is evened,
 * because that evening measures the air against the record it now is.
 */
record TableCorrections() {

    /**
     * Names everything corrected about the tables, in order.
     *
     * @return the corrections to apply, first to last
     */
    List<PartTransform> all() {
        return List.of(
            new AlignedTableCaptions(),
            new FittedTableWidths(),
            new SymmetricTableCells(),
            new CompactTableCellLists(),
            new SymmetricTableMargins(),
            new SourceFieldsRecords(),
            new EqualizedRecordGaps()
        );
    }
}
