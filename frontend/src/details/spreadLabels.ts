/**
 * Moves label positions apart so each is at least `gap` from the next, staying within [min, max]
 * where they fit. Returns positions in the input's order.
 */
export function spreadLabels(wanted: number[], gap: number, min: number, max: number): number[] {
    const order = wanted.map((_, i) => i).toSorted((a, b) => wanted[a] - wanted[b])
    const placed = order.map((i) => Math.max(wanted[i], min))
    for (let i = 1; i < placed.length; i++) placed[i] = Math.max(placed[i], placed[i - 1] + gap)
    if (placed.length > 0 && placed[placed.length - 1] > max) {
        placed[placed.length - 1] = max
        for (let i = placed.length - 2; i >= 0; i--) placed[i] = Math.min(placed[i], placed[i + 1] - gap)
    }
    const result = new Array<number>(wanted.length)
    order.forEach((original, rank) => (result[original] = placed[rank]))
    return result
}
