import { describe, expect, it } from 'vitest'
import type { WatchedItem } from '../types'
import { compareVisit, type Visits } from './lastVisit'

// Thursday. Noon UTC, so the weekday is the same in every time zone.
const NOW = new Date('2026-12-31T12:00:00Z')

function item(id: number, price: number): WatchedItem {
    return {
        id,
        name: `Item ${id}`,
        productUrl: `https://store.example/products/item-${id}`,
        platform: 'SHOPIFY',
        storeDomain: 'store.myshopify.com',
        productRef: `gid://shopify/ProductVariant/${id}`,
        targetPrice: 10,
        firstPrice: price,
        lastPrice: price,
        alerted: false,
        bestCode: null,
        bestCodePrice: null,
        effectivePrice: price,
    }
}

function ago(minutes: number): string {
    return new Date(NOW.getTime() - minutes * 60 * 1000).toISOString()
}

const DAY = 24 * 60

describe('compareVisit', () => {
    it('says nothing on a first visit, but remembers it', () => {
        const { line, next } = compareVisit(null, [item(1, 50)], NOW)
        expect(line).toBeNull()
        expect(next.latest.prices).toEqual({ 1: 50 })
    })

    it('counts drops since the last visit and names its day', () => {
        const stored: Visits = { latest: { at: ago(2 * DAY), prices: { 1: 50, 2: 30, 3: 20 } }, previous: null }
        const { line } = compareVisit(stored, [item(1, 45), item(2, 25), item(3, 22)], NOW)
        expect(line).toBe('2 prices dropped since Tuesday.')
    })

    it('keeps comparing with the same baseline after a reload', () => {
        const baseline = { at: ago(DAY), prices: { 1: 50 } }
        const first = compareVisit({ latest: baseline, previous: null }, [item(1, 40)], NOW)
        const reload = compareVisit(first.next, [item(1, 40)], new Date(NOW.getTime() + 60 * 1000))
        expect(first.line).toBe('1 price dropped since yesterday.')
        expect(reload.line).toBe('1 price dropped since yesterday.')
    })

    it('ignores rises and items added since', () => {
        const stored: Visits = { latest: { at: ago(3 * 60), prices: { 1: 50 } }, previous: null }
        expect(compareVisit(stored, [item(1, 55), item(2, 5)], NOW).line).toBeNull()
    })
})
