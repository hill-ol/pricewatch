import { describe, expect, it } from 'vitest'
import { priceScale } from './priceScale'

describe('priceScale', () => {
    it('uses round steps with room past both prices', () => {
        expect(priceScale(211.25, 350)).toEqual({ min: 150, max: 400, step: 50, ticks: [150, 200, 250, 300, 350, 400] })
    })

    it('works with either price first', () => {
        expect(priceScale(325, 300)).toEqual(priceScale(300, 325))
        expect(priceScale(300, 325).ticks).toEqual([290, 300, 310, 320, 330])
    })

    it('picks 2.5 steps when they fit best', () => {
        expect(priceScale(40, 49).ticks).toEqual([37.5, 40, 42.5, 45, 47.5, 50, 52.5])
    })

    it('still makes a scale when both prices are equal', () => {
        const { min, max } = priceScale(100, 100)
        expect(min).toBeLessThan(100)
        expect(max).toBeGreaterThan(100)
    })

    it('keeps ticks at least a dollar apart for prices of $10 or more', () => {
        expect(priceScale(118, 120).ticks).toEqual([117, 118, 119, 120, 121])
        expect(priceScale(4, 4.5).step).toBeLessThan(1)
    })

    it('never goes below zero', () => {
        expect(priceScale(1, 30).min).toBe(0)
    })
})
