import { useEffect, useRef, useState } from 'react'
import type { FormEvent, KeyboardEvent } from 'react'
import { TrashIcon } from '@phosphor-icons/react'
import type { PromoCode, PromoCodeStatus, WatchedItem } from '../types'
import { addCode, deleteCode, describeError, getCodes } from '../api'
import { money } from '../format'
import { Button } from '../ui/Button'
import { Collapse } from '../ui/Collapse'
import { Field } from '../ui/Field'
import { IconButton } from '../ui/IconButton'
import { EXIT_DURATION_MS, prefersReducedMotion } from '../ui/motion'
import { Notice } from '../ui/Notice'
import { useLoad } from '../ui/useLoad'
import './PromoCodes.css'

type Props = {
    item: WatchedItem
    /** Adding or removing a code can change the item's best price. */
    onItemChange: (item: WatchedItem) => void
}

/** Matches the backend's code pattern and column length. */
const CODE_MAX_LENGTH = 64

const STATUS_TEXT: Record<PromoCodeStatus, string> = {
    VALID: 'Works',
    NOT_APPLICABLE: "Doesn't lower this item's price",
    INVALID: "The store doesn't recognize this code",
    EXPIRED: 'Stopped working',
}

function statusText(code: PromoCode): string {
    if (code.status === 'VALID' && code.discountedPrice !== null) {
        return `${money.format(code.discountedPrice)} with this code`
    }
    return STATUS_TEXT[code.status]
}

/** The item's discount codes, and a form to add one. Each code is checked with the store when added. */
function PromoCodes({ item, onItemChange }: Props) {
    const { data: codes, setData: setCodes, failed } = useLoad<PromoCode[]>(() => getCodes(item.id), [], item.id)
    const [draft, setDraft] = useState('')
    const [saving, setSaving] = useState(false)
    const [addError, setAddError] = useState<string | null>(null)
    // One removal at a time: each answer carries the item's new best price, and two in flight could land out of order.
    const [removingId, setRemovingId] = useState<number | null>(null)
    const [leavingId, setLeavingId] = useState<number | null>(null)
    const [removeError, setRemoveError] = useState<string | null>(null)
    const listRef = useRef<HTMLUListElement>(null)
    const fieldRef = useRef<HTMLInputElement>(null)
    const focusRowAfterRemove = useRef<number | null>(null)

    useEffect(() => {
        if (leavingId === null) return
        const index = focusRowAfterRemove.current
        if (index !== null) {
            focusRowAfterRemove.current = null
            const buttons = listRef.current?.querySelectorAll<HTMLButtonElement>('li:not([inert]) .promo-codes__remove') ?? []
            const target = buttons[Math.min(index, buttons.length - 1)] ?? fieldRef.current
            target?.focus()
        }
        const timer = window.setTimeout(() => {
            setCodes((prev) => prev.filter((c) => c.id !== leavingId))
            setLeavingId(null)
            setRemovingId(null)
        }, prefersReducedMotion() ? 0 : EXIT_DURATION_MS)
        return () => window.clearTimeout(timer)
    }, [leavingId, setCodes])

    async function handleSubmit(event: FormEvent) {
        event.preventDefault()
        const code = draft.trim()
        if (code === '') return
        setSaving(true)
        setAddError(null)
        try {
            const result = await addCode(item.id, code)
            setCodes((prev) =>
                prev.some((c) => c.id === result.code.id)
                    ? prev.map((c) => (c.id === result.code.id ? result.code : c))
                    : [...prev, result.code],
            )
            onItemChange(result.item)
            setDraft('')
        } catch (err) {
            setAddError(describeError(err, "Couldn't check that code. Try again.", { code: 'Code' }))
        } finally {
            setSaving(false)
        }
    }

    async function handleRemove(code: PromoCode, index: number) {
        if (removingId !== null) return
        setRemovingId(code.id)
        setRemoveError(null)
        try {
            const updated = await deleteCode(item.id, code.id)
            if (listRef.current?.contains(document.activeElement)) focusRowAfterRemove.current = index
            onItemChange(updated)
            setLeavingId(code.id)
        } catch (err) {
            setRemoveError(describeError(err, `Couldn't remove ${code.code}. Try again.`))
            setRemovingId(null)
        }
    }

    function handleKeyDown(event: KeyboardEvent<HTMLInputElement>) {
        // Esc clears the field instead of closing the surrounding <dialog>. Cancelling the keydown is what stops the close.
        if (event.key === 'Escape' && draft !== '') {
            event.preventDefault()
            setDraft('')
            setAddError(null)
        }
    }

    return (
        <section className="details__section">
            <h3>Discount codes</h3>
            {failed && (
                <Notice tone="danger" variant="inline">
                    Couldn't load this item's codes.
                </Notice>
            )}
            {codes.length > 0 && (
                <ul className="promo-codes__list" ref={listRef}>
                    {codes.map((code, index) => (
                        <li key={code.id} className="promo-codes__item" inert={code.id === leavingId}>
                            <Collapse open={code.id !== leavingId}>
                                <div className={code.status === 'VALID' ? 'promo-codes__row promo-codes__row--valid' : 'promo-codes__row'}>
                                    <span className="promo-codes__code">{code.code}</span>
                                    <span className="promo-codes__status">{statusText(code)}</span>
                                    {code.source === 'EMAIL' && <span className="promo-codes__source">From email</span>}
                                    {/* aria-disabled, not disabled: a disabled button drops focus, and the user is on it. */}
                                    <IconButton
                                        label={`Remove code ${code.code}`}
                                        title="Remove"
                                        className="promo-codes__remove"
                                        icon={<TrashIcon size={16} className="promo-codes__trash" />}
                                        aria-disabled={removingId !== null || undefined}
                                        aria-busy={removingId === code.id || undefined}
                                        onClick={() => handleRemove(code, index)}
                                    />
                                </div>
                            </Collapse>
                        </li>
                    ))}
                </ul>
            )}
            {removeError && (
                <Notice tone="danger" variant="inline">
                    {removeError}
                </Notice>
            )}
            <form className="promo-codes__form" onSubmit={handleSubmit}>
                <Field
                    ref={fieldRef}
                    label="Add a code"
                    hint="PriceWatch checks it with the store right away."
                    value={draft}
                    onChange={(event) => {
                        setDraft(event.target.value)
                        setAddError(null)
                    }}
                    onKeyDown={handleKeyDown}
                    error={addError}
                    autoComplete="off"
                    spellCheck={false}
                    maxLength={CODE_MAX_LENGTH}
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
