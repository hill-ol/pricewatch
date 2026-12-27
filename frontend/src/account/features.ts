import { createContext } from 'react'
import type { Me } from '../types'

/** What the signed-in account can use. featuresFor is the one place that decides it. */
export type Features = {
    /** Product and Purchase links. Off in a demo, whose sample stores aren't real sites. */
    storeLinks: boolean
    /** Store addresses are the admin's own Gmail, so only the admin has them. */
    storeEmails: boolean
    emailAlerts: boolean
}

export function featuresFor(me: Me): Features {
    return {
        storeLinks: !me.demo,
        storeEmails: me.admin,
        emailAlerts: !me.demo,
    }
}

export const FeaturesContext = createContext<Features>({ storeLinks: true, storeEmails: false, emailAlerts: true })
