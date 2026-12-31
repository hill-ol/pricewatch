import type { ComponentPropsWithoutRef, ElementType } from 'react'
import './Card.css'

type OwnProps<T extends ElementType> = {
    /** The element to render, e.g. "article" or "form". Defaults to "div". */
    as?: T
}

export type CardProps<T extends ElementType = 'div'> = OwnProps<T> & Omit<ComponentPropsWithoutRef<T>, keyof OwnProps<T>>

/** A bordered surface. Padding and layout stay with the component using it. */
export function Card<T extends ElementType = 'div'>({ as, className, ...rest }: CardProps<T>) {
    const Component: ElementType = as ?? 'div'
    return <Component className={['card', className].filter(Boolean).join(' ')} {...rest} />
}
