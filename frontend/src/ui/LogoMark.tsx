import { BellRingingIcon } from '@phosphor-icons/react'
import './LogoMark.css'

/** The bell in its tile. sm: the top bar · lg: the sign-in screen */
export function LogoMark({ size = 'sm' }: { size?: 'sm' | 'lg' }) {
    return (
        <span className={`logo-mark logo-mark--${size}`}>
            <BellRingingIcon size={size === 'sm' ? 18 : 24} weight="duotone" />
        </span>
    )
}
