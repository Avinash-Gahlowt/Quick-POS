package com.pos.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class GstTaxEngine {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    public GstTaxResult calculateInclusive(List<GstLine> lines, Object ignoredMode) {
        Map<Integer, Long> slabTotals = new LinkedHashMap<>();
        long total = 0;
        for (GstLine line : lines) {
            validate(line);
            long lineTotal = Math.multiplyExact(line.inclusiveUnitPricePaise(), line.quantity());
            slabTotals.merge(line.gstRate(), lineTotal, Math::addExact);
            total = Math.addExact(total, lineTotal);
        }

        List<GstSlab> slabs = new ArrayList<>();
        long taxable = 0;
        long gst = 0;
        for (Map.Entry<Integer, Long> entry : slabTotals.entrySet()) {
            int rate = entry.getKey();
            long slabTotal = entry.getValue();
            BigDecimal slabRupees = BigDecimal.valueOf(slabTotal).movePointLeft(2);
            BigDecimal divisor = ONE_HUNDRED.add(BigDecimal.valueOf(rate)).movePointLeft(2);
            BigDecimal baseRupees = slabRupees.divide(divisor, 2, RoundingMode.HALF_UP);
            long basePaise = baseRupees.movePointRight(2).longValueExact();
            BigDecimal cgstRupees = baseRupees.multiply(BigDecimal.valueOf(rate)).divide(BigDecimal.valueOf(200), 2, RoundingMode.HALF_UP);
            long cgstPaise = cgstRupees.movePointRight(2).longValueExact();
            slabs.add(new GstSlab(rate, slabTotal, basePaise, cgstPaise, cgstPaise));
            taxable = Math.addExact(taxable, basePaise);
            gst = Math.addExact(gst, cgstPaise + cgstPaise);
        }
        return new GstTaxResult(taxable, gst, total, slabs);
    }

    public GstTaxResult calculateExclusive(List<GstLine> lines) {
        Map<Integer, Long> slabTotals = new LinkedHashMap<>();
        long baseTotal = 0;
        for (GstLine line : lines) {
            validate(line);
            long lineBase = Math.multiplyExact(line.inclusiveUnitPricePaise(), line.quantity());
            slabTotals.merge(line.gstRate(), lineBase, Math::addExact);
            baseTotal = Math.addExact(baseTotal, lineBase);
        }

        List<GstSlab> slabs = new ArrayList<>();
        long taxable = 0;
        long gst = 0;
        long customerTotal = 0;
        for (Map.Entry<Integer, Long> entry : slabTotals.entrySet()) {
            int rate = entry.getKey();
            long basePaise = entry.getValue();
            BigDecimal baseRupees = BigDecimal.valueOf(basePaise).movePointLeft(2);
            BigDecimal taxRupees = baseRupees.multiply(BigDecimal.valueOf(rate)).divide(BigDecimal.valueOf(200), 2, RoundingMode.HALF_UP);
            long taxPaise = taxRupees.movePointRight(2).longValueExact();
            slabs.add(new GstSlab(rate, basePaise, basePaise, taxPaise, taxPaise));
            taxable = Math.addExact(taxable, basePaise);
            gst = Math.addExact(gst, taxPaise + taxPaise);
            customerTotal = Math.addExact(customerTotal, basePaise + taxPaise + taxPaise);
        }
        return new GstTaxResult(taxable, gst, customerTotal, slabs);
    }

    private void validate(GstLine line) {
        if (line == null || line.inclusiveUnitPricePaise() < 0 || line.quantity() < 1 || line.quantity() > 99) {
            throw new IllegalArgumentException("Invalid GST line");
        }
        if (line.gstRate() != 0 && line.gstRate() != 5 && line.gstRate() != 12 && line.gstRate() != 18) {
            throw new IllegalArgumentException("Invalid GST slab");
        }
    }
}
