import type { ButtonHTMLAttributes, ReactNode, Ref } from 'react'
import './IconButton.css'

export type IconButtonSize = 'sm' | 'md'

export type IconButtonProps = Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children' | 'aria-label'> & {
    /**
     * What the button does, e.g. "Remove Antique Ivory (Large)". Required: an icon alone has no
     * name, so this becomes the screen-reader label and, unless `title` is given, the hover tooltip.
     */
    label: string
    /** The icon, e.g. <TrashIcon size={16} />. */
    icon: ReactNode
    /** sm: inline next to text · md: standalone, e.g. a dialog's close button */
    size?: IconButtonSize
    ref?: Ref<HTMLButtonElement>
}

export function IconButton({ label, icon, size = 'sm', title, className, type = 'button', ...rest }: IconButtonProps) {
    return (
        <button
            type={type}
            className={['icon-button', `icon-button--${size}`, className].filter(Boolean).join(' ')}
            aria-label={label}
            title={title ?? label}
            {...rest}
        >
            {icon}
        </button>
    )
}
