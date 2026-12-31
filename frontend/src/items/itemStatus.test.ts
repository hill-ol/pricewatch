import { describe, expect, it } from 'vitest'
import type { WatchedItem } from '../types'
import { gap, orderWatchlist, statusLine } from './itemStatus'

let nextId = 1

function item(overrides: Partial<WatchedItem> = {}): WatchedItem {
    const id = nextId++
    return {
        id,
        name: `Item ${id}`,
        productUrl: `https://store.example/products/item-${id}`,
        platform: 'SHOPIFY',
        storeDomain: 'store.myshopify.com',
        productRef: `gid://shopify/ProductVariant/${id}`,
        targetPrice: 100,
        firstPrice: null,
        lastPrice: null,
        alerted: false,
        bestCode: null,
        bestCodePrice: null,
        effectivePrice: null,
        ...overrides,
    }
}

function priced(lastPrice: number, targetPrice: number, overrides: Partial<WatchedItem> = {}): WatchedItem {
    return item({ lastPrice, effectivePrice: lastPrice, firstPrice: lastPrice, targetPrice, ...overrides })
}

describe('gap', () => {
    it('is null before the first check', () => {
        expect(gap(item())).toBeNull()
    })

    it('is negative when the price is under the target', () => {
        expect(gap(priced(118, 120))).toBe(-2)
    })

    it('measures from the price with the best code', () => {
        const pourOver = priced(72, 60, { bestCode: 'WELCOME15', bestCodePrice: 61.2, effectivePrice: 61.2 })
        expect(gap(pourOver)).toBeCloseTo(1.2)
    })
})

describe('statusLine', () => {
    it('says the first check is coming', () => {
        expect(statusLine(item())).toBe('First check on its way')
    })

    it('says how far under the target a deal is', () => {
        expect(statusLine(priced(118, 120))).toBe('Below target by $2')
    })

    it('says when the price is exactly the target', () => {
        expect(statusLine(priced(120, 120))).toBe('At your target')
    })

    it('rounds float noise away in the distance left', () => {
        // 61.2 - 60 is 1.2000000000000028 in floating point.
        const pourOver = priced(72, 60, { bestCode: 'WELCOME15', bestCodePrice: 61.2, effectivePrice: 61.2 })
        expect(statusLine(pourOver)).toBe('$1.20 to go')
    })
})

describe('orderWatchlist', () => {
    const pending = item({ name: 'Pending' })
    const far = priced(126, 95, { name: 'Far' })
    const close = priced(29.5, 28, { name: 'Close' })
    const slightDeal = priced(118, 120, { name: 'Slight deal' })
    const bigDeal = priced(80, 100, { name: 'Big deal' })

    const names = (items: WatchedItem[]) => items.map((i) => i.name)

    it('puts deals first, then the closest to target, then unchecked items', () => {
        const ordered = orderWatchlist([pending, far, slightDeal, close, bigDeal])
        expect(names(ordered)).toEqual(['Big deal', 'Slight deal', 'Close', 'Far', 'Pending'])
    })

    it('leads with the closest item when nothing is at target', () => {
        expect(orderWatchlist([far, pending, close])[0].name).toBe('Close')
    })

    it('keeps the original order for ties', () => {
        const first = priced(110, 100, { name: 'First' })
        const second = priced(110, 100, { name: 'Second' })
        const otherPending = item({ name: 'Other pending' })
        expect(names(orderWatchlist([first, pending, second, otherPending])))
            .toEqual(['First', 'Second', 'Pending', 'Other pending'])
    })

    it('leaves the input array alone', () => {
        const input = [far, bigDeal]
        orderWatchlist(input)
        expect(names(input)).toEqual(['Far', 'Big deal'])
    })

    it('handles an empty list', () => {
        expect(orderWatchlist([])).toEqual([])
    })
})
