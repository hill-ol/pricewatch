import { useId } from 'react'
import { Input } from './Input'
import type { InputProps } from './Input'
import './Field.css'

export type FieldProps = Omit<InputProps, 'id' | 'size'> & {
    label: string
    /** Help text under the input. */
    hint?: string
    /** Error under the input; also marks the input invalid. Several messages can be separated by newlines. */
    error?: string | null
}

/**
 * A labeled input. It wires up accessibility itself: the label is linked to the input, and the hint
 * and error are announced with it (aria-describedby), with aria-invalid set while there is an error.
 */
export function Field({ label, hint, error, className, ...inputProps }: FieldProps) {
    const id = useId()
    const hintId = hint ? `${id}-hint` : undefined
    const errorId = error ? `${id}-error` : undefined
    const describedBy = [errorId, hintId].filter(Boolean).join(' ') || undefined

    return (
        <div className={['field', className].filter(Boolean).join(' ')}>
            <label className="field__label" htmlFor={id}>
                {label}
            </label>
            <div className="field__control">
                <Input id={id} aria-describedby={describedBy} aria-invalid={error ? true : undefined} {...inputProps} />
            </div>
            {error && (
                <p className="field__error" id={errorId}>
                    {error}
                </p>
            )}
            {hint && (
                <small className="field__hint" id={hintId}>
                    {hint}
                </small>
            )}
        </div>
    )
}
