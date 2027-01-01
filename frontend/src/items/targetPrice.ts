/**
 * Why a typed target price can't be used, in the site's words, or null when it's fine.
 * The regex reads the text, not a float, so it can't be fooled by rounding (0.29 * 100 isn't 29).
 */
export function targetPriceError(text: string): string | null {
    const target = text.trim()
    if (target === '') return "Enter the price you'd buy it at."
    if (!(Number(target) > 0)) return 'Pick a price above $0.'
    if (!/^\d*(\.\d{1,2})?$/.test(target)) return 'Use dollars and cents, like 45.00.'
    return null
}
