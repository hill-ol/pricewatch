import { use, useState } from 'react'
import type { FormEvent } from 'react'
import { BellRingingIcon, LinkIcon } from '@phosphor-icons/react'
import type { NewItem } from '../types'
import { ApiError, describeError } from '../api'
import { FeaturesContext } from '../account/features'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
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
// storeDomain and variantId are derived from the pasted URL, so their errors appear under it.
const SERVER_FIELDS: Record<string, { field: FormField; subject: string }> = {
    name: { field: 'name', subject: 'Product name' },
    productUrl: { field: 'productUrl', subject: 'Product URL' },
    storeDomain: { field: 'productUrl', subject: "The URL's store address" },
    variantId: { field: 'productUrl', subject: "The URL's variant" },
    targetPrice: { field: 'targetPrice', subject: 'Target price' },
}

function parseProductUrl(url: string) {
    const parsed = new URL(url)
    const variant = parsed.searchParams.get('variant')
    return {
        storeDomain: parsed.hostname,
        // Shopify variant ids are numeric; anything else gets the "pick a size" hint.
        variantId: variant && /^\d+$/.test(variant) ? `gid://shopify/ProductVariant/${variant}` : null,
    }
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

        const { storeDomain, variantId } = parseProductUrl(form.productUrl)
        if (!variantId) {
            setFieldErrors({
                productUrl: 'Pick a size or option on the product page first, then copy the URL. It should include "?variant=".',
            })
            return
        }

        setSubmitting(true)
        try {
            await onAdd({
                name: form.name,
                productUrl: form.productUrl,
                storeDomain,
                variantId,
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
        <Card as="form" className="add-form" onSubmit={handleSubmit}>
            <div className="add-form__heading">
                <h2>Watch New Product</h2>
            </div>
            <p className="add-form__intro">
                Paste a product link, name your price, and we'll tell you when it gets there.
            </p>

            <Field
                label="Product name"
                required
                value={form.name}
                onChange={(e) => update('name', e.target.value)}
                placeholder="e.g. Antique Ivory (Large)"
                error={fieldErrors.name}
            />

            <Field
                label="Product URL"
                icon={<LinkIcon size={16} />}
                required
                type="url"
                value={form.productUrl}
                onChange={(e) => update('productUrl', e.target.value)}
                placeholder="https://lolablankets.com/products/...?variant=..."
                error={fieldErrors.productUrl}
            />

            <Field
                label="Target price (USD)"
                hint={emailAlerts
                    ? "We'll email you the moment it hits this price or lower."
                    : "We'll mark it the moment it hits this price or lower."}
                required
                type="number"
                min="0.01"
                step="0.01"
                value={form.targetPrice}
                onChange={(e) => update('targetPrice', e.target.value)}
                placeholder="250.00"
                error={fieldErrors.targetPrice}
            />

            {formError && (
                <Notice tone="danger" variant="inline">
                    {formError}
                </Notice>
            )}

            <Button type="submit" size="lg" icon={<BellRingingIcon size={16} />} disabled={submitting} busy={submitting}>
                {submitting ? 'Adding...' : 'Start Watching'}
            </Button>
        </Card>
    )
}

export default AddItemForm
