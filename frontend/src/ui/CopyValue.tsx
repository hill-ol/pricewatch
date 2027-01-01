import { useEffect, useState } from 'react'
import { CheckIcon, CopyIcon } from '@phosphor-icons/react'
import { Button } from './Button'
import './CopyValue.css'

const COPIED_MS = 2000

type Props = {
    value: string
    /** One line, cut off with "…" (the full value is on hover and still copied whole). */
    truncate?: boolean
}

/** A value with a Copy button that says "Copied" for two seconds. */
export function CopyValue({ value, truncate = false }: Props) {
    const [copied, setCopied] = useState(false)

    useEffect(() => {
        if (!copied) return
        const timer = setTimeout(() => setCopied(false), COPIED_MS)
        return () => clearTimeout(timer)
    }, [copied])

    async function copy() {
        try {
            await navigator.clipboard.writeText(value)
            setCopied(true)
        } catch {
            // Clipboard blocked: the value is on screen to copy.
        }
    }

    return (
        <div className="copy-value">
            <span className={truncate ? 'copy-value__text copy-value__text--truncate' : 'copy-value__text'} title={value}>
                {value}
            </span>
            <Button
                variant="secondary"
                size="sm"
                icon={copied ? <CheckIcon size={16} className="copy-value__check" /> : <CopyIcon size={16} />}
                onClick={copy}
            >
                {copied ? 'Copied' : 'Copy'}
            </Button>
        </div>
    )
}
