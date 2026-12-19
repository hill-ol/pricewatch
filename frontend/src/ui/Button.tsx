import type { AnchorHTMLAttributes, ButtonHTMLAttributes, ReactNode } from 'react'
import './Button.css'

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'subtle'
export type ButtonSize = 'xs' | 'sm' | 'md' | 'lg'

type CommonProps = {
    /** primary: main action · secondary: bordered alternative · ghost: accent text · subtle: muted text */
    variant?: ButtonVariant
    /** xs: inline in tight spaces · sm: inline actions · md: standalone · lg: a form's main action */
    size?: ButtonSize
    /** Icon before the label, e.g. <BellRingingIcon size={16} />. */
    icon?: ReactNode
    /** Icon after the label, e.g. a chevron. */
    iconEnd?: ReactNode
    className?: string
    children: ReactNode
}

function classes(variant: ButtonVariant, size: ButtonSize, className?: string) {
    return ['button', `button--${variant}`, `button--${size}`, className].filter(Boolean).join(' ')
}

function Content({ icon, iconEnd, children }: Pick<CommonProps, 'icon' | 'iconEnd' | 'children'>) {
    return (
        <>
            {icon}
            {children}
            {iconEnd}
        </>
    )
}

export type ButtonProps = CommonProps &
    Omit<ButtonHTMLAttributes<HTMLButtonElement>, keyof CommonProps> & {
        /** Shows a progress cursor and marks the button busy for screen readers, e.g. while saving. */
        busy?: boolean
    }

export function Button({
    variant = 'primary',
    size = 'md',
    icon,
    iconEnd,
    busy = false,
    className,
    children,
    type = 'button',
    ...rest
}: ButtonProps) {
    return (
        // type defaults to "button": inside a form, the HTML default ("submit") would submit it by accident.
        <button type={type} className={classes(variant, size, className)} aria-busy={busy || undefined} {...rest}>
            <Content icon={icon} iconEnd={iconEnd}>
                {children}
            </Content>
        </button>
    )
}

export type ButtonLinkProps = CommonProps &
    Omit<AnchorHTMLAttributes<HTMLAnchorElement>, keyof CommonProps> & { href: string }

/** A link that looks like a Button, for actions that navigate (e.g. to a store's product page). */
export function ButtonLink({ variant = 'primary', size = 'md', icon, iconEnd, className, children, ...rest }: ButtonLinkProps) {
    return (
        <a className={classes(variant, size, className)} {...rest}>
            <Content icon={icon} iconEnd={iconEnd}>
                {children}
            </Content>
        </a>
    )
}
