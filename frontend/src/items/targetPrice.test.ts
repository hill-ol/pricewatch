import { describe, expect, it } from 'vitest'
import { targetPriceError } from './targetPrice'

describe('targetPriceError', () => {
    it('accepts dollars, or dollars and cents', () => {
        for (const text of ['300', '45.5', '45.99', ' 12.00 ', '.5']) {
            expect(targetPriceError(text)).toBeNull()
        }
    })

    it('asks for a price when there is none', () => {
        expect(targetPriceError('  ')).toBe("Enter the price you'd buy it at.")
    })

    it('wants a price above zero', () => {
        for (const text of ['0', '-5', 'abc']) {
            expect(targetPriceError(text)).toBe('Pick a price above $0.')
        }
    })

    it('turns away fractions of a cent and other number spellings', () => {
        for (const text of ['45.999', '1e3', '0x10']) {
            expect(targetPriceError(text)).toBe('Use dollars and cents, like 45.00.')
        }
    })
})
