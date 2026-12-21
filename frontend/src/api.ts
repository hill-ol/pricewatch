import type { Invite, Me, NewItem, PricePoint, PromoCode, StoreEmail, WatchedItem } from './types'

// Every call to the backend goes through here, on the same origin: in dev Vite proxies the API to
// Spring Boot, and in the Docker image Spring Boot serves this app itself.

// The backend's RFC 9457 error body (see ApiExceptionHandler). Validation errors add `errors`.
type Problem = {
    detail?: string
    errors?: Record<string, string>
}

export class ApiError extends Error {
    readonly status: number
    /** Human-readable reason from the server, when it sent one. */
    readonly detail: string | null
    /** Field name → message, for validation errors. */
    readonly fieldErrors: Record<string, string>

    constructor(method: string, path: string, status: number, problem: Problem = {}) {
        super(problem.detail ?? `${method} ${path} failed with ${status}`)
        this.status = status
        this.detail = problem.detail ?? null
        this.fieldErrors = problem.errors ?? {}
    }
}

async function readProblem(res: Response): Promise<Problem> {
    if (!res.headers.get('Content-Type')?.includes('json')) return {}
    try {
        return await res.json()
    } catch {
        return {}
    }
}

let onUnauthorized: () => void = () => {}

/** Called on any 401: the session has ended, so the app goes back to sign-in. */
export function setUnauthorizedHandler(handler: () => void) {
    onUnauthorized = handler
}

// Spring Security sets the CSRF token in this cookie and expects it back in a header on every change.
function csrfHeader(method: string): Record<string, string> {
    if (method === 'GET' || method === 'HEAD') return {}
    const cookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='))
    return cookie ? { 'X-XSRF-TOKEN': decodeURIComponent(cookie.slice('XSRF-TOKEN='.length)) } : {}
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const method = init.method ?? 'GET'
    const res = await fetch(path, {
        ...init,
        headers: {
            ...(init.body ? { 'Content-Type': 'application/json' } : {}),
            ...csrfHeader(method),
            ...init.headers,
        },
    })
    if (!res.ok) {
        if (res.status === 401) onUnauthorized()
        throw new ApiError(method, path, res.status, await readProblem(res))
    }
    // DELETE (204) and sign-out (200) send no body.
    return (res.headers.get('Content-Type')?.includes('json') ? await res.json() : undefined) as T
}

/** Who is signed in, or null when no one is. */
export async function getMe(): Promise<Me | null> {
    try {
        return await request<Me>('/me')
    } catch (err) {
        if (err instanceof ApiError && err.status === 401) return null
        throw err
    }
}

export function signOut(): Promise<void> {
    return request('/logout', { method: 'POST' })
}

/** False when the backend has the demo turned off (or can't be reached). */
export async function isDemoOn(): Promise<boolean> {
    try {
        await request('/demo')
        return true
    } catch {
        return false
    }
}

/** Signs this browser in to a new demo account. */
export function startDemo(): Promise<void> {
    return request('/demo', { method: 'POST' })
}

export function getInvites(): Promise<Invite[]> {
    return request('/invites')
}

/** A blank email makes a link anyone can use. */
export function createInvite(email: string): Promise<{ invite: Invite; url: string }> {
    return request('/invites', { method: 'POST', body: JSON.stringify({ email: email.trim() || null }) })
}

export function revokeInvite(id: number): Promise<void> {
    return request(`/invites/${id}`, { method: 'DELETE' })
}

export function getItems(): Promise<WatchedItem[]> {
    return request('/items')
}

export function createItem(item: NewItem): Promise<WatchedItem> {
    return request('/items', { method: 'POST', body: JSON.stringify(item) })
}

export function updateTargetPrice(id: number, targetPrice: number): Promise<WatchedItem> {
    return request(`/items/${id}`, { method: 'PATCH', body: JSON.stringify({ targetPrice }) })
}

export function deleteItem(id: number): Promise<void> {
    return request(`/items/${id}`, { method: 'DELETE' })
}

export function getPriceHistory(id: number): Promise<PricePoint[]> {
    return request(`/items/${id}/history`)
}

export function getCodes(itemId: number): Promise<PromoCode[]> {
    return request(`/items/${itemId}/codes`)
}

/** Checks the code with the store. Returns the item too, since its best price may change. */
export function addCode(itemId: number, code: string): Promise<{ code: PromoCode; item: WatchedItem }> {
    return request(`/items/${itemId}/codes`, { method: 'POST', body: JSON.stringify({ code }) })
}

/** Returns the item with its best code updated. */
export function deleteCode(itemId: number, codeId: number): Promise<WatchedItem> {
    return request(`/items/${itemId}/codes/${codeId}`, { method: 'DELETE' })
}

export function getStoreEmail(itemId: number): Promise<StoreEmail> {
    return request(`/items/${itemId}/store-email`)
}

/**
 * A message to show the user for a failed request: each invalid field (using `fieldLabels`
 * for friendly names), otherwise the server's explanation, otherwise `fallback`.
 * Network failures and errors without a body fall back.
 */
export function describeError(
    error: unknown,
    fallback: string,
    fieldLabels: Record<string, string> = {},
): string {
    if (!(error instanceof ApiError)) return fallback
    const fields = Object.entries(error.fieldErrors)
    if (fields.length > 0) {
        return fields.map(([field, message]) => `${fieldLabels[field] ?? field} ${message}`).join('\n')
    }
    return error.detail ?? fallback
}
