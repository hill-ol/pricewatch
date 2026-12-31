import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { IconContext } from '@phosphor-icons/react'
// Fonts are bundled and served by the app itself (Fontsource packages the Google Fonts files),
// so no request ever goes to fonts.googleapis.com. Bodoni uses its standard build on purpose:
// the optical-size build switches to a display cut at large sizes whose hairlines nearly vanish.
import '@fontsource-variable/public-sans'
import '@fontsource-variable/bodoni-moda'
import './ui/tokens.css'
import './index.css'
import AccountGate from './account/AccountGate.tsx'

// App-wide icon weight: thin, so an icon is never heavier than the text beside it.
const iconDefaults = { weight: 'regular' as const }

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <IconContext.Provider value={iconDefaults}>
            <AccountGate />
        </IconContext.Provider>
    </StrictMode>,
)
