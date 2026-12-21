import { useEffect, useEffectEvent, useState } from 'react'

/**
 * Loads data when the component opens, and again if `key` changes. An answer that arrives after the
 * component closed is ignored. `setData` lets the component change the data afterwards.
 */
export function useLoad<T>(load: () => Promise<T>, initial: T, key?: unknown) {
    const [data, setData] = useState(initial)
    const [failed, setFailed] = useState(false)
    const startLoad = useEffectEvent(load)

    useEffect(() => {
        let cancelled = false
        startLoad().then(
            (loaded) => {
                if (!cancelled) setData(loaded)
            },
            () => {
                if (!cancelled) setFailed(true)
            },
        )
        return () => {
            cancelled = true
        }
    }, [key])

    return { data, setData, failed }
}
