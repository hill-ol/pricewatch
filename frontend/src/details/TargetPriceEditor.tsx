import { useEffect, useId, useRef, useState } from 'react'
import type { FormEvent, KeyboardEvent } from 'react'
import { PencilSimpleIcon } from '@phosphor-icons/react'
import { describeError } from '../api'
import { money } from '../format'
import { targetPriceError } from '../items/targetPrice'
import { Button } from '../ui/Button'
import { Input } from '../ui/Input'
import { shake } from '../ui/motion'
import { Notice } from '../ui/Notice'
import './TargetPriceEditor.css'

type Props = {
    value: number
    onSave: (newTarget: number) => Promise<void>
}

function TargetPriceEditor({ value, onSave }: Props) {
    const [editing, setEditing] = useState(false)
    const [draft, setDraft] = useState('')
    const [saving, setSaving] = useState(false)
    const [error, setError] = useState<string | null>(null)
    // Rule errors wait for the first Save, then follow the typing so they clear once fixed.
    const [attempted, setAttempted] = useState(false)
    const editButton = useRef<HTMLButtonElement>(null)
    const input = useRef<HTMLInputElement>(null)
    const returnFocus = useRef(false)
    const errorId = useId()

    const problem = attempted ? targetPriceError(draft) : null
    const message = problem ?? error

    // Leaving edit mode removes the focused control, so put focus back where the user started.
    useEffect(() => {
        if (editing || !returnFocus.current) return
        returnFocus.current = false
        editButton.current?.focus()
    }, [editing])

    function startEditing() {
        setDraft(String(value))
        setError(null)
        setAttempted(false)
        setEditing(true)
    }

    function finishEditing() {
        returnFocus.current = true
        setEditing(false)
        setError(null)
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault()
        setAttempted(true)
        if (targetPriceError(draft)) {
            shake(input.current)
            return
        }
        const parsed = Number(draft)
        if (parsed === value) {
            finishEditing()
            return
        }
        setSaving(true)
        setError(null)
        try {
            await onSave(parsed)
            finishEditing()
        } catch (err) {
            setError(describeError(err, 'Could not save. Try again.', { targetPrice: 'Target' }))
        } finally {
            setSaving(false)
        }
    }

    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>) {
        if (event.key === 'Escape') {
            // Cancelling the keydown stops the surrounding <dialog> from closing.
            event.preventDefault()
            finishEditing()
        }
    }

    if (!editing) {
        return (
            <div className="target-editor">
                <span className="target-editor__value">{money.format(value)}</span>
                <Button
                    ref={editButton}
                    variant="subtle"
                    size="xs"
                    className="target-editor__edit"
                    icon={<PencilSimpleIcon size={14} className="target-editor__pencil" />}
                    onClick={startEditing}
                    aria-label="Edit target price"
                >
                    Edit
                </Button>
            </div>
        )
    }

    return (
        <form className="target-editor target-editor--editing" noValidate onSubmit={handleSubmit}>
            <div className="target-editor__row">
                <span className="target-editor__currency">$</span>
                <Input
                    ref={input}
                    size="sm"
                    noSpinners
                    type="number"
                    inputMode="decimal"
                    min="0.01"
                    step="0.01"
                    value={draft}
                    onChange={(event) => setDraft(event.target.value)}
                    onKeyDown={handleKeyDown}
                    aria-label="New target price in USD"
                    aria-invalid={problem !== null}
                    aria-describedby={message ? errorId : undefined}
                    disabled={saving}
                    autoFocus
                />
            </div>
            <div className="target-editor__actions">
                <Button
                    type="submit"
                    variant="secondary"
                    size="xs"
                    disabled={saving}
                    busy={saving}
                >
                    {saving ? (
                        'Saving…'
                    ) : (
                        <>
                            Save<span className="visually-hidden"> target price</span>
                        </>
                    )}
                </Button>
                <Button
                    variant="subtle"
                    size="xs"
                    onClick={finishEditing}
                    disabled={saving}
                    aria-label="Cancel editing"
                >
                    Cancel
                </Button>
            </div>
            {message && (
                <Notice id={errorId} tone="danger" variant="inline">
                    {message}
                </Notice>
            )}
        </form>
    )
}

export default TargetPriceEditor