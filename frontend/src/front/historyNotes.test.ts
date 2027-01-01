import { describe, expect, it } from 'vitest'
import type { PricePoint, WatchedItem } from '../types'
import { pickNotes } from './historyNotes'

// Thursday. Noon UTC, so the weekday is the same in every time zone.
const NOW = new Date('2026-12-31T12:00:00Z')

let nextId = 1

function item(price: number, targetPrice: number): WatchedItem {
    const id = nextId++
    return {
        id,
        name: `Item ${id}`,
        productUrl: `https://store.example/products/item-${id}`,
        platform: 'SHOPIFY',
        storeDomain: 'store.myshopify.com',
        productRef: `gid://shopify/ProductVariant/${id}`,
        targetPrice,
        firstPrice: price,
        lastPrice: price,
        alerted: false,
        bestCode: null,
        bestCodePrice: null,
        effectivePrice: price,
    }
}

/** Pairs of days before NOW and price, oldest first. */
function history(...checks: [daysAgo: number, price: number][]): PricePoint[] {
    return checks.map(([daysAgo, price]) => ({
        price,
        checkedAt: new Date(NOW.getTime() - daysAgo * 24 * 60 * 60 * 1000).toISOString(),
    }))
}

describe('pickNotes', () => {
    it('names the day of a recent drop and calls out a record low', () => {
        const watched = item(80, 70)
        const [note] = pickNotes([{ item: watched, points: history([20, 90], [10, 95], [2, 80]) }], NOW)
        expect(note).toEqual({ item: watched, kind: 'drop', text: "Dropped $15 on Tuesday. Lowest it's been." })
    })

    it('says today and yesterday instead of a weekday', () => {
        const today = pickNotes([{ item: item(80, 70), points: history([3, 90], [0, 80]) }], NOW)
        const yesterday = pickNotes([{ item: item(80, 70), points: history([3, 90], [1, 80]) }], NOW)
        expect(today[0].text).toBe("Dropped $10 today. Lowest it's been.")
        expect(yesterday[0].text).toBe("Dropped $10 yesterday. Lowest it's been.")
    })

    it('does not count a drop a week ago as recent', () => {
        const notes = pickNotes([{ item: item(80, 75), points: history([20, 90], [7, 80]) }], NOW)
        expect(notes).toEqual([])
    })

    it('reminds you when the price has been at your target before', () => {
        const [note] = pickNotes([{ item: item(90, 75), points: history([30, 90], [25, 70], [20, 90]) }], NOW)
        expect(note.kind).toBe('been-there')
        expect(note.text).toBe('Was $70 on Dec 6, within your target. It could get there again.')
    })

    it('flags a target well below anything seen, but not one just under', () => {
        const far = pickNotes([{ item: item(100, 60), points: history([30, 110], [10, 100]) }], NOW)
        const near = pickNotes([{ item: item(100, 95), points: history([30, 110], [10, 100]) }], NOW)
        expect(far[0].text).toBe('Never below $100 in 30 days. Your target may be out of reach.')
        expect(near).toEqual([])
    })

    it('counts a discount code when judging whether a target is in reach', () => {
        const withCode = { ...item(61, 60), lastPrice: 72, bestCode: 'SAVE15' }
        const [note] = pickNotes([{ item: withCode, points: history([31, 72], [20, 72]) }], NOW)
        expect(note.kind).toBe('quiet')
    })

    it('notices a price that has not moved in weeks', () => {
        const [note] = pickNotes([{ item: item(50, 48), points: history([40, 50], [20, 50], [1, 50]) }], NOW)
        expect(note.text).toBe("Hasn't moved in 40 days.")
    })

    it('says nothing about a new item', () => {
        expect(pickNotes([{ item: item(50, 40), points: history([0, 50]) }], NOW)).toEqual([])
        expect(pickNotes([{ item: item(50, 40), points: [] }], NOW)).toEqual([])
    })

    it('ranks drops first, the bigger drop ahead, and keeps one note per item', () => {
        const quiet = { item: item(50, 48), points: history([40, 50]) }
        const small = { item: item(95, 50), points: history([30, 50], [20, 100], [2, 95]) }
        const big = { item: item(60, 50), points: history([20, 100], [1, 60]) }
        const notes = pickNotes([quiet, small, big], NOW, 2)
        expect(notes.map((note) => note.item)).toEqual([big.item, small.item])
        expect(notes.map((note) => note.kind)).toEqual(['drop', 'drop'])
    })
})
