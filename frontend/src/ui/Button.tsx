import type { AnchorHTMLAttributes, ButtonHTMLAttributes, ReactNode, Ref } from 'react'
import './Button.css'

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'subtle'
export type ButtonSize = 'xs' | 'sm' | 'md' | 'lg'

type CommonProps = {
    /** primary: main action · secondary: bordered alternative · ghost: plain text · subtle: muted text */
    variant?: ButtonVariant
    /** xs: inline in tight spaces · sm: inline actions · md: standalone · lg: a form's main action */
    size?: ButtonSize
    /** Icon before the label, e.g. <PencilSimpleIcon size={14} />. */
    icon?: ReactNode
    className?: string
    children: ReactNode
}

function classes(variant: ButtonVariant, size: ButtonSize, className?: string) {
    return ['button', `button--${variant}`, `button--${size}`, className].filter(Boolean).join(' ')
}

export type ButtonProps = CommonProps &
    Omit<ButtonHTMLAttributes<HTMLButtonElement>, keyof CommonProps> & {
        /** Shows a progress cursor and marks the button busy for screen readers, e.g. while saving. */
        busy?: boolean
        ref?: Ref<HTMLButtonElement>
    }

export function Button({
    variant = 'primary',
    size = 'md',
    icon,
    busy = false,
    className,
    children,
    type = 'button',
    ...rest
}: ButtonProps) {
    return (
        // type defaults to "button": inside a form, the HTML default ("submit") would submit it by accident.
        <button type={type} className={classes(variant, size, className)} aria-busy={busy || undefined} {...rest}>
            {icon}
            {children}
        </button>
    )
}

export type ButtonLinkProps = CommonProps &
    Omit<AnchorHTMLAttributes<HTMLAnchorElement>, keyof CommonProps> & { href: string }

/** A link that looks like a Button, for actions that navigate (e.g. to a store's product page). */
export function ButtonLink({ variant = 'primary', size = 'md', icon, className, children, ...rest }: ButtonLinkProps) {
    return (
        <a className={classes(variant, size, className)} {...rest}>
            {icon}
            {children}
        </a>
    )
}
