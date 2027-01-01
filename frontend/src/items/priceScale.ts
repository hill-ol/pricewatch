export type PriceScale = { min: number; max: number; step: number; ticks: number[] }

/** Rounds up to 1, 2, 2.5 or 5 times a power of ten. */
function niceStep(rough: number): number {
    const power = 10 ** Math.floor(Math.log10(rough))
    const fraction = rough / power
    const nice = fraction <= 1 ? 1 : fraction <= 2 ? 2 : fraction <= 2.5 ? 2.5 : fraction <= 5 ? 5 : 10
    return nice * power
}

/**
 * A scale with round dollar ticks covering both prices, about `count` steps wide.
 * Each end gets at least half a step of room, so no price sits on the edge.
 */
export function priceScale(a: number, b: number, count = 4): PriceScale {
    const low = Math.min(a, b)
    const high = Math.max(a, b)
    const span = high - low || Math.max(high * 0.2, 1)
    // Cents-apart ticks are noise once prices reach $10.
    const step = Math.max(niceStep(span / count), high >= 10 ? 1 : 0)
    const min = Math.max(0, Math.floor((low - step / 2) / step) * step)
    const max = Math.ceil((high + step / 2) / step) * step
    const ticks: number[] = []
    // Rounding to cents keeps steps like 0.25 from drifting.
    for (let i = 0; min + i * step <= max + step / 1000; i++) ticks.push(Math.round((min + i * step) * 100) / 100)
    return { min, max, step, ticks }
}
