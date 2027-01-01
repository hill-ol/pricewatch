import { use, useState } from 'react'
import type { FormEvent } from 'react'
import type { NewItem } from '../types'
import { ApiError, describeError } from '../api'
import { FeaturesContext } from '../account/features'
import { Button } from '../ui/Button'
import { Field } from '../ui/Field'
import { shake } from '../ui/motion'
import { Notice } from '../ui/Notice'
import { FIELD_ORDER, nameFromUrl, validateNewItem } from './addItem'
import type { NewItemErrors, NewItemField, NewItemForm } from './addItem'
import './AddItemForm.css'

type Props = {
    onAdd: (item: NewItem) => Promise<void>
}

const emptyForm: NewItemForm = {
    productUrl: '',
    name: '',
    targetPrice: '',
}

// Where each server-side field error is shown, and what to call the field in the message.
const SERVER_FIELDS: Record<string, { field: NewItemField; subject: string }> = {
    name: { field: 'name', subject: 'Product name' },
    productUrl: { field: 'productUrl', subject: 'Product URL' },
    targetPrice: { field: 'targetPrice', subject: 'Target price' },
}

/** Groups the server's field errors under the form field each belongs to, one line per message. */
function toFieldErrors(fieldErrors: Record<string, string>): NewItemErrors {
    const errors: NewItemErrors = {}
    for (const [serverField, message] of Object.entries(fieldErrors)) {
        const target = SERVER_FIELDS[serverField] ?? { field: 'productUrl' as const, subject: serverField }
        const line = `${target.subject} ${message}`
        errors[target.field] = errors[target.field] ? `${errors[target.field]}\n${line}` : line
    }
    return errors
}

function shakeInvalid(form: HTMLFormElement, errors: NewItemErrors) {
    for (const field of FIELD_ORDER) {
        const input = form.elements.namedItem(field)
        if (errors[field] && input instanceof HTMLInputElement) shake(input)
    }
}

function AddItemForm({ onAdd }: Props) {
    const { emailAlerts } = use(FeaturesContext)
    const [form, setForm] = useState(emptyForm)
    const [fieldErrors, setFieldErrors] = useState<NewItemErrors>({})
    // For problems that aren't about one field, e.g. the server being unreachable.
    const [formError, setFormError] = useState<string | null>(null)
    const [submitting, setSubmitting] = useState(false)
    // Until the person types a name of their own, the name follows the link.
    const [nameTyped, setNameTyped] = useState(false)

    function update(field: NewItemField, value: string) {
        setForm((prev) => ({ ...prev, [field]: value }))
        // Editing a field clears its error, so stale messages don't linger.
        setFieldErrors((prev) => ({ ...prev, [field]: undefined }))
    }

    function updateLink(value: string) {
        update('productUrl', value)
        if (!nameTyped) update('name', nameFromUrl(value))
    }

    function updateName(value: string) {
        update('name', value)
        setNameTyped(value !== '')
    }

    async function handleSubmit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault()
        // currentTarget is null after the await.
        const formElement = event.currentTarget
        setFormError(null)
        const errors = validateNewItem(form)
        setFieldErrors(errors)
        const first = FIELD_ORDER.find((field) => errors[field])
        if (first) {
            const input = formElement.elements.namedItem(first)
            if (input instanceof HTMLInputElement) input.focus()
            shakeInvalid(formElement, errors)
            return
        }
        setSubmitting(true)
        try {
            await onAdd({
                name: form.name,
                productUrl: form.productUrl,
                targetPrice: Number(form.targetPrice),
            })
            setForm(emptyForm)
            setNameTyped(false)
        } catch (err) {
            if (err instanceof ApiError && Object.keys(err.fieldErrors).length > 0) {
                const serverErrors = toFieldErrors(err.fieldErrors)
                setFieldErrors(serverErrors)
                shakeInvalid(formElement, serverErrors)
            } else {
                setFormError(describeError(err, 'Could not add this item. Check the fields and try again.'))
            }
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <form className="add-bar" aria-label="Watch a new product" noValidate onSubmit={handleSubmit}>
            <Field
                className="add-bar__url"
                label="Product link"
                name="productUrl"
                required
                type="url"
                value={form.productUrl}
                onChange={(e) => updateLink(e.target.value)}
                placeholder="https://store.com/products/..."
                error={fieldErrors.productUrl}
            />
            <Field
                label="Name"
                name="name"
                required
                value={form.name}
                onChange={(e) => updateName(e.target.value)}
                placeholder="e.g. Wool Scarf"
                error={fieldErrors.name}
            />
            <Field
                label="Target price"
                name="targetPrice"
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
                {submitting ? 'Adding…' : 'Watch'}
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
