import type { InputHTMLAttributes, Ref } from 'react'
import './Input.css'

export type InputSize = 'sm' | 'md'

export type InputProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'size'> & {
    /** md: form fields · sm: compact inline editing */
    size?: InputSize
    /** Hide the browser's number spinners (they crowd narrow inputs). */
    noSpinners?: boolean
    ref?: Ref<HTMLInputElement>
}

/** A bare text input. Use Field to give it a label, hint and error; use Input alone when the label lives elsewhere. */
export function Input({ size = 'md', noSpinners = false, className, ...rest }: InputProps) {
    const classes = ['input', `input--${size}`, noSpinners && 'input--no-spinners', className].filter(Boolean).join(' ')
    return <input className={classes} {...rest} />
}
