import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { IconContext } from '@phosphor-icons/react'
import '@fontsource-variable/plus-jakarta-sans'
import './ui/tokens.css'
import './index.css'
import App from './App.tsx'

// App-wide icon defaults. "bold" keeps small icons (12-16px) as legible as the text beside them;
// decorative icons opt into weight="duotone" individually.
const iconDefaults = { weight: 'bold' as const }

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <IconContext.Provider value={iconDefaults}>
            <App />
        </IconContext.Provider>
    </StrictMode>,
)
