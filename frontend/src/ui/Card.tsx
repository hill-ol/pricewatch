import type { ComponentPropsWithoutRef, ElementType } from 'react'
import './Card.css'

export type CardVariant = 'raised' | 'inset'

type OwnProps<T extends ElementType> = {
    /** The element to render, e.g. "article" or "form". Defaults to "div". */
    as?: T
    /** raised: a white surface on the page · inset: a tinted panel inside another card */
    variant?: CardVariant
    /** Dashed border, for placeholders such as an empty list. */
    dashed?: boolean
    /** Pointer cursor and a hover highlight, for cards that open something when clicked. */
    interactive?: boolean
}

export type CardProps<T extends ElementType = 'div'> = OwnProps<T> & Omit<ComponentPropsWithoutRef<T>, keyof OwnProps<T>>

/**
 * A bordered surface. It owns only the surface (background, border, radius, hover); padding and
 * layout stay with the component using it, since they differ for every card.
 */
export function Card<T extends ElementType = 'div'>({
    as,
    variant = 'raised',
    dashed = false,
    interactive = false,
    className,
    ...rest
}: CardProps<T>) {
    const Component: ElementType = as ?? 'div'
    const classes = [
        'card',
        `card--${variant}`,
        dashed && 'card--dashed',
        interactive && 'card--interactive',
        className,
    ]
        .filter(Boolean)
        .join(' ')
    return <Component className={classes} {...rest} />
}
