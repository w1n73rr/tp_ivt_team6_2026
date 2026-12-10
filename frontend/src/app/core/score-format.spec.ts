import { formatPercent, formatScore } from './score-format';

it('formats fractional and legacy integer scores without changing server values', () => {
  expect(formatScore(2.5)).toBe('2,50');
  expect(formatScore(1 / 3)).toBe('0,33');
  expect(formatScore(2 / 3)).toBe('0,67');
  expect(formatScore(0)).toBe('0,00');
  expect(formatScore(5)).toBe('5,00');
  expect(formatPercent(50)).toBe('50,0');
  expect(formatPercent(100 / 3)).toBe('33,3');
  expect(formatPercent(200 / 3)).toBe('66,7');
});
