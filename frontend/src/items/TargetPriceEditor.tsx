import { useState } from 'react'
import type { FormEvent, KeyboardEvent } from 'react'
import { CheckIcon, PencilSimpleIcon, XIcon } from '@phosphor-icons/react'
import { describeError } from '../api'
import { money } from '../format'
import { Button } from '../ui/Button'
import { IconButton } from '../ui/IconButton'
import { Input } from '../ui/Input'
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

    const parsed = Number(draft)
    const valid = draft.trim() !== '' && Number.isFinite(parsed) && parsed > 0
    const unchanged = valid && parsed === value

    function startEditing() {
        setDraft(String(value))
        setError(null)
        setEditing(true)
    }

    function cancel() {
        setEditing(false)
        setError(null)
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault()
        if (!valid) return
        if (unchanged) {
            cancel()
            return
        }
        setSaving(true)
        setError(null)
        try {
            await onSave(parsed)
            setEditing(false)
        } catch (err) {
            setError(describeError(err, 'Could not save. Try again.', { targetPrice: 'Target' }))
        } finally {
            setSaving(false)
        }
    }

    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>) {
        if (event.key === 'Escape') {
            // Stop the surrounding <dialog> from treating Esc as "close modal".
            event.preventDefault()
            event.stopPropagation()
            cancel()
        }
    }

    if (!editing) {
        return (
            <div className="target-editor">
                <span className="target-editor__value">{money.format(value)}</span>
                <IconButton
                    label="Edit target price"
                    title="Edit target"
                    icon={<PencilSimpleIcon size={14} />}
                    onClick={startEditing}
                />
            </div>
        )
    }

    return (
        <form className="target-editor target-editor--editing" onSubmit={handleSubmit}>
            <div className="target-editor__row">
                <span className="target-editor__currency">$</span>
                <Input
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
                    aria-invalid={!valid}
                    disabled={saving}
                    autoFocus
                />
            </div>
            <div className="target-editor__actions">
                <Button
                    type="submit"
                    variant="ghost"
                    size="xs"
                    icon={<CheckIcon size={14} />}
                    disabled={!valid || saving}
                    busy={saving}
                    aria-label="Save target price"
                >
                    {saving ? 'Saving...' : 'Save'}
                </Button>
                <Button
                    variant="subtle"
                    size="xs"
                    icon={<XIcon size={14} />}
                    onClick={cancel}
                    disabled={saving}
                    aria-label="Cancel editing"
                >
                    Cancel
                </Button>
            </div>
            {error && (
                <Notice tone="danger" variant="inline">
                    {error}
                </Notice>
            )}
        </form>
    )
}

export default TargetPriceEditor
