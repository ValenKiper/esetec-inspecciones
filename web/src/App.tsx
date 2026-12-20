import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AvisosProvider } from './components/avisos'
import { Layout } from './components/Layout'
import { Cargando } from './components/ui'
import { SesionProvider, useSesion } from './data/sesion'
import { UsuariosProvider } from './data/usuarios'
import { Certificaciones } from './pages/Certificaciones'
import { Certificar } from './pages/Certificar'
import { Inspector } from './pages/Inspector'
import { Inspectores } from './pages/Inspectores'
import { Login } from './pages/Login'
import { Realizados } from './pages/Realizados'

function Rutas() {
  const { cargando, usuario } = useSesion()
  if (cargando) return <Cargando texto="Iniciando…" />
  if (!usuario) return <Login />
  return (
    <UsuariosProvider>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/realizados" element={<Realizados />} />
          <Route path="/inspectores" element={<Inspectores />} />
          <Route path="/inspectores/:id" element={<Inspector />} />
          <Route path="/certificar" element={<Certificar />} />
          <Route path="/certificaciones" element={<Certificaciones />} />
          <Route path="*" element={<Navigate to="/realizados" replace />} />
        </Route>
      </Routes>
    </UsuariosProvider>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <AvisosProvider>
        <SesionProvider>
          <Rutas />
        </SesionProvider>
      </AvisosProvider>
    </BrowserRouter>
  )
}
