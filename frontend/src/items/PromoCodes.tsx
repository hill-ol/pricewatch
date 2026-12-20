import { useEffect, useState } from 'react'
import type { FormEvent, KeyboardEvent } from 'react'
import { TrashIcon } from '@phosphor-icons/react'
import type { PromoCode, PromoCodeStatus, WatchedItem } from '../types'
import { addCode, deleteCode, describeError, getCodes } from '../api'
import { money } from '../format'
import { Button } from '../ui/Button'
import { Field } from '../ui/Field'
import { IconButton } from '../ui/IconButton'
import './PromoCodes.css'

type Props = {
    item: WatchedItem
    /** Adding or removing a code can change the item's best price. */
    onItemChange: (item: WatchedItem) => void
}

const STATUS_TEXT: Record<PromoCodeStatus, string> = {
    VALID: 'Works',
    NOT_APPLICABLE: "Doesn't lower this item's price",
    INVALID: "The store doesn't recognize this code",
    EXPIRED: 'Stopped working',
}

function describe(code: PromoCode): string {
    if (code.status === 'VALID' && code.discountedPrice !== null) {
        return `${money.format(code.discountedPrice)} with this code`
    }
    return STATUS_TEXT[code.status]
}

/** The item's discount codes, and a form to add one. Each code is checked with the store when added. */
function PromoCodes({ item, onItemChange }: Props) {
    const [codes, setCodes] = useState<PromoCode[]>([])
    const [draft, setDraft] = useState('')
    const [saving, setSaving] = useState(false)
    const [error, setError] = useState<string | null>(null)

    useEffect(() => {
        let cancelled = false
        getCodes(item.id)
            .then((loaded) => {
                if (!cancelled) setCodes(loaded)
            })
            .catch(() => {
                if (!cancelled) setError("Couldn't load this item's codes.")
            })
        return () => {
            cancelled = true
        }
    }, [item.id])

    async function handleSubmit(event: FormEvent) {
        event.preventDefault()
        const code = draft.trim()
        if (code === '') return
        setSaving(true)
        setError(null)
        try {
            const result = await addCode(item.id, code)
            setCodes((prev) => [...prev.filter((c) => c.id !== result.code.id), result.code])
            onItemChange(result.item)
            setDraft('')
        } catch (err) {
            setError(describeError(err, "Couldn't check that code. Try again.", { code: 'Code' }))
        } finally {
            setSaving(false)
        }
    }

    async function handleRemove(code: PromoCode) {
        setError(null)
        try {
            const updated = await deleteCode(item.id, code.id)
            setCodes((prev) => prev.filter((c) => c.id !== code.id))
            onItemChange(updated)
        } catch (err) {
            setError(describeError(err, `Couldn't remove ${code.code}. Try again.`))
        }
    }

    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>) {
        // Esc clears the field instead of closing the surrounding <dialog>.
        if (event.key === 'Escape' && draft !== '') {
            event.preventDefault()
            event.stopPropagation()
            setDraft('')
        }
    }

    return (
        <section className="details__section">
            <h3>Discount codes</h3>
            {codes.length > 0 && (
                <ul className="promo-codes__list">
                    {codes.map((code) => (
                        <li
                            key={code.id}
                            className={code.status === 'VALID' ? 'promo-codes__row promo-codes__row--valid' : 'promo-codes__row'}
                        >
                            <span className="promo-codes__code">{code.code}</span>
                            <span className="promo-codes__status">{describe(code)}</span>
                            {code.source === 'EMAIL' && <span className="promo-codes__source">From email</span>}
                            <IconButton
                                label={`Remove code ${code.code}`}
                                title="Remove"
                                icon={<TrashIcon size={16} />}
                                onClick={() => handleRemove(code)}
                            />
                        </li>
                    ))}
                </ul>
            )}
            <form className="promo-codes__form" onSubmit={handleSubmit}>
                <Field
                    label="Add a code"
                    hint="PriceWatch checks it with the store right away."
                    value={draft}
                    onChange={(event) => setDraft(event.target.value)}
                    onKeyDown={handleKeyDown}
                    error={error}
                    autoComplete="off"
                    spellCheck={false}
                    maxLength={64}
                    className="promo-codes__field"
                />
                <Button type="submit" busy={saving} disabled={saving || draft.trim() === ''}>
                    {saving ? 'Checking…' : 'Check code'}
                </Button>
            </form>
        </section>
    )
}

export default PromoCodes
