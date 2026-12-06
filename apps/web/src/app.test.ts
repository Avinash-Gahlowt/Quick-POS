import { describe, expect, it } from 'vitest';

const appTitle = 'POS';

describe('web foundation', () => {
  it('uses the POS product title', () => {
    expect(appTitle).toBe('POS');
  });
});
