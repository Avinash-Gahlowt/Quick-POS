import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { calculateInclusive } from '../src/index.js';

const fixture = JSON.parse(readFileSync(new URL('../../contracts/fixtures/TFX-001.json', import.meta.url), 'utf8')); 

describe('TFX-001', () => {
  it('matches the reference inclusive GST bill', () => {
    const result = calculateInclusive(fixture.lines.map((line: any) => ({
      quantity: line.quantity,
      inclusiveUnitPricePaise: line.inclusiveUnitPricePaise,
      gstRate: line.gstRate
    })));
    expect(result.totalAmountPaise).toBe(fixture.expected.totalAmountPaise);
    expect(result.taxableAmountPaise).toBe(fixture.expected.taxableAmountPaise);
    expect(result.gstAmountPaise).toBe(fixture.expected.gstAmountPaise);
    expect(result.slabs).toEqual(fixture.expected.slabs);
  });
});
