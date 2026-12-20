import { initializeApp } from 'firebase/app'
import { connectAuthEmulator, getAuth } from 'firebase/auth'
import { connectFirestoreEmulator, initializeFirestore, memoryLocalCache, persistentLocalCache, persistentMultipleTabManager } from 'firebase/firestore'

const config = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET,
  appId: import.meta.env.VITE_FIREBASE_APP_ID,
}

/** Desarrollo local contra los emuladores de Firebase (ver web/README.md). */
const EMULADOR = import.meta.env.VITE_EMULADOR === 'true'

export const configuracionCompleta = Boolean(config.apiKey && config.projectId && config.authDomain)

export const app = initializeApp(config)
export const auth = getAuth(app)
auth.languageCode = 'es'

// Caché local compartida entre pestañas: la web abre más rápido y aguanta cortes cortos de red.
export const db = initializeFirestore(app, {
  localCache: EMULADOR ? memoryLocalCache() : persistentLocalCache({ tabManager: persistentMultipleTabManager() }),
})

if (EMULADOR) {
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true })
  connectFirestoreEmulator(db, '127.0.0.1', 8080)
}

export const COL = {
  trabajos: 'trabajos',
  resultados: 'resultados',
  usuarios: 'usuarios',
  certificaciones: 'certificaciones',
} as const
