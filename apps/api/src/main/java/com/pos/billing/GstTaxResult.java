package com.pos.billing;

import java.util.List;

public record GstTaxResult(long taxableAmountPaise, long gstAmountPaise, long totalAmountPaise, List<GstSlab> slabs) {
}
