import { use, useState } from 'react'
import type { FormEvent } from 'react'
import type { NewItem } from '../types'
import { ApiError, describeError } from '../api'
import { FeaturesContext } from '../account/features'
import { Button } from '../ui/Button'
import { Field } from '../ui/Field'
import { Notice } from '../ui/Notice'
import './AddItemForm.css'

type Props = {
    onAdd: (item: NewItem) => Promise<void>
}

const emptyForm = {
    name: '',
    productUrl: '',
    targetPrice: '',
}

type FormField = keyof typeof emptyForm
type FieldErrors = Partial<Record<FormField, string>>

// Where each server-side field error is shown, and what to call the field in the message.
const SERVER_FIELDS: Record<string, { field: FormField; subject: string }> = {
    name: { field: 'name', subject: 'Product name' },
    productUrl: { field: 'productUrl', subject: 'Product URL' },
    targetPrice: { field: 'targetPrice', subject: 'Target price' },
}

/** Groups the server's field errors under the form field each belongs to, one line per message. */
function toFieldErrors(fieldErrors: Record<string, string>): FieldErrors {
    const errors: FieldErrors = {}
    for (const [serverField, message] of Object.entries(fieldErrors)) {
        const target = SERVER_FIELDS[serverField] ?? { field: 'productUrl' as const, subject: serverField }
        const line = `${target.subject} ${message}`
        errors[target.field] = errors[target.field] ? `${errors[target.field]}\n${line}` : line
    }
    return errors
}

function AddItemForm({ onAdd }: Props) {
    const { emailAlerts } = use(FeaturesContext)
    const [form, setForm] = useState(emptyForm)
    const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
    // For problems that aren't about one field, e.g. the server being unreachable.
    const [formError, setFormError] = useState<string | null>(null)
    const [submitting, setSubmitting] = useState(false)

    function update(field: FormField, value: string) {
        setForm((prev) => ({ ...prev, [field]: value }))
        // Editing a field clears its error, so stale messages don't linger.
        setFieldErrors((prev) => ({ ...prev, [field]: undefined }))
    }

    async function handleSubmit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault()
        setFieldErrors({})
        setFormError(null)
        setSubmitting(true)
        try {
            await onAdd({
                name: form.name,
                productUrl: form.productUrl,
                targetPrice: Number(form.targetPrice),
            })
            setForm(emptyForm)
        } catch (err) {
            if (err instanceof ApiError && Object.keys(err.fieldErrors).length > 0) {
                setFieldErrors(toFieldErrors(err.fieldErrors))
            } else {
                setFormError(describeError(err, 'Could not add this item. Check the fields and try again.'))
            }
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <form className="add-bar" aria-label="Watch a new product" onSubmit={handleSubmit}>
            <Field
                className="add-bar__url"
                label="Product link"
                required
                type="url"
                value={form.productUrl}
                onChange={(e) => update('productUrl', e.target.value)}
                placeholder="https://store.com/products/..."
                error={fieldErrors.productUrl}
            />
            <Field
                label="Name"
                required
                value={form.name}
                onChange={(e) => update('name', e.target.value)}
                placeholder="e.g. Wool Scarf"
                error={fieldErrors.name}
            />
            <Field
                label="Target price"
                required
                type="number"
                min="0.01"
                step="0.01"
                value={form.targetPrice}
                onChange={(e) => update('targetPrice', e.target.value)}
                placeholder="45.00"
                error={fieldErrors.targetPrice}
            />
            <Button type="submit" size="lg" className="add-bar__submit" disabled={submitting} busy={submitting}>
                {submitting ? 'Adding...' : 'Watch'}
            </Button>
            {formError && (
                <Notice tone="danger" variant="inline" className="add-bar__wide">
                    {formError}
                </Notice>
            )}
            <p className="add-bar__note">
                {emailAlerts
                    ? "We'll email you the moment it hits your target or lower."
                    : "We'll mark it the moment it hits your target or lower."}
            </p>
        </form>
    )
}

export default AddItemForm
