import { describe, expect, it } from 'vitest'
import type { PricePoint } from '../types'
import { biggestDrop, extremes, priceMoves, trendTitle } from './priceHistory'

// Noon UTC, so the formatted day is the same in every time zone.
function history(...prices: number[]): PricePoint[] {
    return prices.map((price, i) => ({ price, checkedAt: `2026-12-${String(i + 1).padStart(2, '0')}T12:00:00Z` }))
}

describe('priceMoves', () => {
    it('skips checks where the price stayed the same', () => {
        expect(priceMoves(history(80, 80, 72, 72, 75))).toEqual([
            { index: 2, at: '2026-12-03T12:00:00Z', from: 80, to: 72 },
            { index: 4, at: '2026-12-05T12:00:00Z', from: 72, to: 75 },
        ])
    })

    it('finds nothing in a flat or single-check history', () => {
        expect(priceMoves(history(50, 50, 50))).toEqual([])
        expect(priceMoves(history(50))).toEqual([])
    })
})

describe('biggestDrop', () => {
    it('picks the largest fall and ignores rises', () => {
        const moves = priceMoves(history(100, 95, 120, 90, 85))
        expect(biggestDrop(moves)).toMatchObject({ from: 120, to: 90 })
    })

    it('is null when the price only went up', () => {
        expect(biggestDrop(priceMoves(history(10, 12, 15)))).toBeNull()
    })
})

describe('extremes', () => {
    it('dates each extreme to the first time it was seen', () => {
        const result = extremes(history(78, 72, 80, 72))
        expect(result?.lowest).toEqual({ price: 72, checkedAt: '2026-12-02T12:00:00Z' })
        expect(result?.highest).toEqual({ price: 80, checkedAt: '2026-12-03T12:00:00Z' })
    })

    it('is null without any checks', () => {
        expect(extremes([])).toBeNull()
    })
})

describe('trendTitle', () => {
    it('reads the change from the first check to the latest', () => {
        expect(trendTitle(history(78, 80, 72))).toBe('Down $6 since Dec 1')
        expect(trendTitle(history(30, 34.5))).toBe('Up $4.50 since Dec 1')
        expect(trendTitle(history(40, 35, 40))).toBe('Holding at $40 since Dec 1')
    })
})
