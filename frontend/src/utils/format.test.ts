import { describe, expect, it } from 'vitest';
import { formatMoney, remainingTime } from './format';

describe('format helpers', () => {
  it('formats minor units as currency', () => {
    expect(formatMoney(1250, 'USD')).toContain('12.50');
  });

  it('formats remaining time', () => {
    expect(remainingTime('2026-01-01T00:01:05Z', Date.parse('2026-01-01T00:00:00Z'))).toBe('01:05');
  });
});
