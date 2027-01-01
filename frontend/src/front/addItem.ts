export type NewItemForm = {
    productUrl: string
    name: string
    targetPrice: string
}

export type NewItemField = keyof NewItemForm
export type NewItemErrors = Partial<Record<NewItemField, string>>

/** In the order the fields appear, so the first error is the first one the eye reaches. */
export const FIELD_ORDER: NewItemField[] = ['productUrl', 'name', 'targetPrice']

function isWebLink(text: string): boolean {
    try {
        const url = new URL(text)
        return (url.protocol === 'https:' || url.protocol === 'http:') && url.hostname.includes('.')
    } catch {
        return false
    }
}

/** What's missing or malformed, in the site's words. The server still has the final say. */
export function validateNewItem(form: NewItemForm): NewItemErrors {
    const errors: NewItemErrors = {}
    const link = form.productUrl.trim()
    if (link === '') errors.productUrl = 'Paste a link to the product page.'
    else if (!isWebLink(link)) errors.productUrl = "That doesn't look like a link. Copy it from the address bar."

    const name = form.name.trim()
    if (name === '') errors.name = "Give it a name you'll recognize."
    else if (name.length > 255) errors.name = 'Keep the name under 255 characters.'

    const target = form.targetPrice.trim()
    if (target === '') errors.targetPrice = "Enter the price you'd buy it at."
    else if (!(Number(target) > 0)) errors.targetPrice = 'Pick a price above $0.'
    else if (!/^\d*(\.\d{1,2})?$/.test(target)) errors.targetPrice = 'Use dollars and cents, like 45.00.'
    return errors
}

const SMALL_WORDS = new Set(['a', 'an', 'and', 'at', 'by', 'for', 'in', 'of', 'on', 'or', 'the', 'to', 'with'])
// Path parts that name a section of the store, not the product.
const GENERIC_SEGMENT = /^(products?|shop|store|collections?|p|item|\d+)$/i

/** A readable name from a product link's slug: ".../products/the-lola-blanket" gives "The Lola Blanket". */
export function nameFromUrl(link: string): string {
    let url: URL
    try {
        url = new URL(link.trim())
    } catch {
        return ''
    }
    const slug = url.pathname
        .split('/')
        .filter(Boolean)
        .findLast((segment) => !GENERIC_SEGMENT.test(segment))
    if (!slug) return ''

    let text = slug
    try {
        text = decodeURIComponent(slug)
    } catch {
        // A malformed escape: use the slug as it is.
    }
    const words = text.replace(/\.[a-z]+$/i, '').split(/[-_+\s]+/).filter(Boolean)
    return words
        .map((word, i) =>
            i > 0 && SMALL_WORDS.has(word.toLowerCase()) ? word.toLowerCase() : word[0].toUpperCase() + word.slice(1),
        )
        .join(' ')
        .slice(0, 255)
}
