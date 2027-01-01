import { describe, expect, it } from 'vitest'
import { spreadLabels } from './spreadLabels'

describe('spreadLabels', () => {
    it('leaves labels that are already apart', () => {
        expect(spreadLabels([10, 50, 90], 20, 0, 100)).toEqual([10, 50, 90])
    })

    it('pushes crowded labels down, keeping input order in the result', () => {
        expect(spreadLabels([60, 50, 55], 20, 0, 200)).toEqual([90, 50, 70])
    })

    it('pulls labels back up when they would pass the bottom', () => {
        expect(spreadLabels([95, 98], 20, 0, 100)).toEqual([80, 100])
    })

    it('keeps labels below the top', () => {
        expect(spreadLabels([-5, 30], 20, 10, 100)).toEqual([10, 30])
    })
})
