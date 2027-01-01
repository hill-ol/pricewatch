import { describe, expect, it } from 'vitest'
import { nameFromUrl, validateNewItem } from './addItem'

const valid = { productUrl: 'https://lolablankets.com/products/the-lola-blanket', name: 'Lola Blanket', targetPrice: '300' }

describe('validateNewItem', () => {
    it('accepts a complete form', () => {
        expect(validateNewItem(valid)).toEqual({})
    })

    it('asks for each missing field', () => {
        expect(validateNewItem({ productUrl: ' ', name: '', targetPrice: '' })).toEqual({
            productUrl: 'Paste a link to the product page.',
            name: "Give it a name you'll recognize.",
            targetPrice: "Enter the price you'd buy it at.",
        })
    })

    it('turns away text that is not a web link', () => {
        for (const productUrl of ['lola blanket', 'ftp://store.com/item', 'https://localhost/products/x']) {
            expect(validateNewItem({ ...valid, productUrl }).productUrl).toBe(
                "That doesn't look like a link. Copy it from the address bar.",
            )
        }
    })

    it('wants a positive price in dollars and cents', () => {
        expect(validateNewItem({ ...valid, targetPrice: '0' }).targetPrice).toBe('Pick a price above $0.')
        expect(validateNewItem({ ...valid, targetPrice: '-5' }).targetPrice).toBe('Pick a price above $0.')
        expect(validateNewItem({ ...valid, targetPrice: '45.999' }).targetPrice).toBe('Use dollars and cents, like 45.00.')
        expect(validateNewItem({ ...valid, targetPrice: '45.5' })).toEqual({})
    })
})

describe('nameFromUrl', () => {
    it('reads the product slug', () => {
        expect(nameFromUrl('https://lolablankets.com/products/the-lola-blanket')).toBe('The Lola Blanket')
        expect(nameFromUrl('https://shop.example/collections/sale/products/wool-scarf?variant=123')).toBe('Wool Scarf')
        expect(nameFromUrl('https://woo.example/product/mug-with-lid/')).toBe('Mug with Lid')
    })

    it('keeps capitals and drops a file extension', () => {
        expect(nameFromUrl('https://store.example/products/tee-XL.html')).toBe('Tee XL')
    })

    it('decodes escaped characters', () => {
        expect(nameFromUrl('https://store.example/products/caf%C3%A9-mug')).toBe('Café Mug')
    })

    it('gives nothing when there is no slug to read', () => {
        expect(nameFromUrl('https://store.example/')).toBe('')
        expect(nameFromUrl('https://store.example/products/12345')).toBe('')
        expect(nameFromUrl('not a link')).toBe('')
    })
})
