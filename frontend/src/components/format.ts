// Display formatting done on strings only, so no float math touches money.

/** "1234567.5" -> "₹12,34,567.50" (Indian digit grouping). */
export function formatMoney(value: string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '-';
  let s = value.trim();
  const negative = s.startsWith('-');
  if (negative || s.startsWith('+')) s = s.slice(1);
  const [intRaw, fracRaw = ''] = s.split('.');
  const intPart = intRaw.replace(/^0+(?=\d)/, '') || '0';
  const frac = (fracRaw + '00').slice(0, 2);
  let grouped = intPart;
  if (intPart.length > 3) {
    const last3 = intPart.slice(-3);
    const rest = intPart.slice(0, -3).replace(/\B(?=(\d{2})+(?!\d))/g, ',');
    grouped = `${rest},${last3}`;
  }
  return `${negative ? '-' : ''}₹${grouped}.${frac}`;
}

/** Signed money for buy/sell amounts: "+₹1,000.00" / "-₹500.00". */
export function formatSignedMoney(value: string): string {
  if (isZero(value)) return formatMoney(value);
  return value.trim().startsWith('-') ? formatMoney(value) : `+${formatMoney(value)}`;
}

export function formatPercent(value: string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '-';
  return `${value}%`;
}

export function formatUnits(value: string | null | undefined): string {
  if (!value) return '-';
  return value.includes('.') ? value.replace(/\.?0+$/, '') : value;
}

export function isZero(value: string): boolean {
  return !/[1-9]/.test(value);
}

export function isNegative(value: string): boolean {
  return value.trim().startsWith('-') && !isZero(value);
}

export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '-';
  const d = new Date(iso.length === 10 ? `${iso}T00:00:00` : iso);
  return d.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '-';
  return new Date(iso).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' });
}

export const ASSET_LABEL = { FIXED_DEPOSIT: 'Fixed deposit', MUTUAL_FUND: 'Mutual fund', STOCK: 'Stock' } as const;

export const REQUEST_LABEL = {
  REBALANCE: 'Rebalance',
  FD_OPEN: 'Open FD',
  TRADE_ORDER: 'Trade order',
  SIP: 'SIP / redemption',
  ADVISORY: 'Advisory question',
} as const;

/** A positive amount with up to 2 decimals, as the backend accepts. */
export function validateAmount(value: string, label = 'Amount', min?: string): string | null {
  const v = value.trim();
  if (!v) return `${label} is required`;
  if (!/^\d{1,12}(\.\d{1,2})?$/.test(v)) return `${label} must be a number with at most 2 decimals`;
  if (isZero(v)) return `${label} must be greater than zero`;
  if (min && compareDecimal(v, min) < 0) return `${label} must be at least ${formatMoney(min)}`;
  return null;
}

/** Compares two non-negative decimal strings without converting to floating point. */
export function compareDecimal(a: string, b: string): number {
  const [ai, af = ''] = a.split('.');
  const [bi, bf = ''] = b.split('.');
  const an = ai.replace(/^0+/, '');
  const bn = bi.replace(/^0+/, '');
  if (an.length !== bn.length) return an.length > bn.length ? 1 : -1;
  if (an !== bn) return an > bn ? 1 : -1;
  const len = Math.max(af.length, bf.length);
  const ap = af.padEnd(len, '0');
  const bp = bf.padEnd(len, '0');
  return ap === bp ? 0 : ap > bp ? 1 : -1;
}
