// Remembers which price drops have already been celebrated, so the confetti shows once per drop
// rather than on every reload. Stored per browser; if storage is unavailable (private mode,
// blocked site data) it simply celebrates again, which is harmless.

const STORAGE_KEY = 'pricewatch:celebrated'
const MAX_REMEMBERED = 200

/** One drop = one item at one price. A new, lower price is a new drop worth celebrating. */
export function celebrationKey(itemId: number, price: number): string {
    return `${itemId}:${price}`
}

function read(): string[] {
    try {
        const value = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]')
        return Array.isArray(value) ? value : []
    } catch {
        return []
    }
}

export function hasCelebrated(key: string): boolean {
    return read().includes(key)
}

export function markCelebrated(key: string): void {
    try {
        const keys = read().filter((k) => k !== key)
        keys.push(key)
        localStorage.setItem(STORAGE_KEY, JSON.stringify(keys.slice(-MAX_REMEMBERED)))
    } catch {
        // Storage unavailable: nothing to do.
    }
}
