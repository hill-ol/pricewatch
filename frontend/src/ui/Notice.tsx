import type { HTMLAttributes, ReactNode } from 'react'
import './Notice.css'

/** accent: a neutral prompt or update · danger: something went wrong */
export type NoticeTone = 'accent' | 'danger'
/** banner: a tinted box · inline: plain colored text, e.g. under a form */
export type NoticeVariant = 'banner' | 'inline'

export type NoticeProps = Omit<HTMLAttributes<HTMLDivElement>, 'children'> & {
    tone: NoticeTone
    variant?: NoticeVariant
    /** Buttons shown on the right of a banner, e.g. Cancel / Remove. */
    actions?: ReactNode
    children: ReactNode
}

/**
 * An inline message. Danger notices are announced right away (role="alert"); others are announced
 * politely (role="status"). Pass `role` to override, e.g. "alertdialog" for a confirmation.
 */
export function Notice({ tone, variant = 'banner', actions, className, role, children, ...rest }: NoticeProps) {
    const classes = ['notice', `notice--${tone}`, `notice--${variant}`, className].filter(Boolean).join(' ')
    return (
        <div className={classes} role={role ?? (tone === 'danger' ? 'alert' : 'status')} {...rest}>
            <span className="notice__message">{children}</span>
            {actions && <div className="notice__actions">{actions}</div>}
        </div>
    )
}
