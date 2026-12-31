import { Fragment } from 'react'
import { money } from '../format'
import './DisplayPrice.css'

const withCents = new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
})

type Props = {
    value: number
    className?: string
}

/** A price in Bodoni with raised cents, like a shelf tag. Display sizes only (32px and up). */
export function DisplayPrice({ value, className }: Props) {
    return (
        <span className={['display-price', className].filter(Boolean).join(' ')}>
            <span className="visually-hidden">{money.format(value)}</span>
            <span aria-hidden="true">
                {withCents.formatToParts(value).map((part, i) => {
                    if (part.type === 'decimal') return null
                    if (part.type === 'currency' || part.type === 'fraction') {
                        return <span key={i} className="display-price__minor">{part.value}</span>
                    }
                    return <Fragment key={i}>{part.value}</Fragment>
                })}
            </span>
        </span>
    )
}