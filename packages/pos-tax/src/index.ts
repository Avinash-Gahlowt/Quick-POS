export type TaxMode = 'INCLUSIVE' | 'EXCLUSIVE';
export interface CartLine { quantity: number; inclusiveUnitPricePaise: number; gstRate: 0 | 5 | 12 | 18 }
export interface TaxSlab { gstRate: number; slabTotalPaise: number; basePaise: number; cgstPaise: number; sgstPaise: number }
export interface TaxResult { taxableAmountPaise: number; gstAmountPaise: number; totalAmountPaise: number; slabs: TaxSlab[] }

function roundHalfUpRupeesToPaise(value: number): number {
  return Math.round((value + Number.EPSILON) * 100);
}

export function calculateInclusive(lines: readonly CartLine[]): TaxResult {
  const totals = new Map<number, number>();
  let total = 0;
  for (const line of lines) {
    if (!Number.isInteger(line.quantity) || line.quantity < 1 || line.quantity > 99) throw new Error('Invalid quantity');
    if (line.inclusiveUnitPricePaise < 0) throw new Error('Invalid price');
    const lineTotal = line.inclusiveUnitPricePaise * line.quantity;
    totals.set(line.gstRate, (totals.get(line.gstRate) ?? 0) + lineTotal);
    total += lineTotal;
  }
  const slabs: TaxSlab[] = [];
  let taxable = 0;
  let gst = 0;
  for (const [gstRate, slabTotalPaise] of totals) {
    const slabRupees = slabTotalPaise / 100;
    const baseRupees = slabRupees / (1 + gstRate / 100);
    const basePaise = roundHalfUpRupeesToPaise(baseRupees);
    const cgstPaise = roundHalfUpRupeesToPaise(baseRupees * gstRate / 200);
    slabs.push({gstRate, slabTotalPaise, basePaise, cgstPaise, sgstPaise: cgstPaise});
    taxable += basePaise;
    gst += cgstPaise * 2;
  }
  return {taxableAmountPaise: taxable, gstAmountPaise: gst, totalAmountPaise: total, slabs};
}
