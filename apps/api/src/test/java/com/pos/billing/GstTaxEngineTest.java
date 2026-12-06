package com.pos.billing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GstTaxEngineTest {

    record CartLine(long inclusiveUnitPricePaise, int quantity, int gstRate) {}

    @Test
    void tfx001InclusiveFixtureShouldMatchReferenceBill() {
        GstTaxEngine engine = new GstTaxEngine();
        GstTaxResult result = engine.calculateInclusive(List.of(
                new GstLine(4500, 4, 5),
                new GstLine(8000, 1, 12),
                new GstLine(18500, 1, 5),
                new GstLine(12500, 1, 12),
                new GstLine(9000, 1, 18),
                new GstLine(7500, 1, 18),
                new GstLine(6000, 1, 12)
        ), null);

        assertThat(result.taxableAmountPaise()).isEqualTo(72406);
        assertThat(result.gstAmountPaise()).isEqualTo(7094);
        assertThat(result.totalAmountPaise()).isEqualTo(79500);
        assertThat(result.slabs()).containsExactly(
                new GstSlab(5, 36500, 34762, 869, 869),
                new GstSlab(12, 26500, 23661, 1420, 1420),
                new GstSlab(18, 16500, 13983, 1258, 1258)
        );
    }
}
