import type { Trabajo } from './tipos'

function distanciaKm(a: Trabajo, b: Trabajo): number {
  const R = 6371
  const rad = (g: number) => (g * Math.PI) / 180
  const dLat = rad(b.latitud! - a.latitud!)
  const dLng = rad(b.longitud! - a.longitud!)
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.latitud!)) * Math.cos(rad(b.latitud!)) * Math.sin(dLng / 2) ** 2
  return 2 * R * Math.asin(Math.sqrt(h))
}

/**
 * Sugerencia de orden: arranca por el primero de la lista y va siempre al más cercano que falte
 * (vecino más próximo). Los trabajos sin ubicación quedan al final, en el orden que tenían.
 */
export function sugerirOrdenPorCercania(trabajos: Trabajo[]): Trabajo[] {
  const conUbic = trabajos.filter((t) => t.latitud != null && t.longitud != null)
  const sinUbic = trabajos.filter((t) => t.latitud == null || t.longitud == null)
  if (conUbic.length <= 2) return [...conUbic, ...sinUbic]
  const resto = conUbic.slice(1)
  const orden = [conUbic[0]]
  while (resto.length) {
    const ultimo = orden[orden.length - 1]
    let mejor = 0
    for (let i = 1; i < resto.length; i++) if (distanciaKm(ultimo, resto[i]) < distanciaKm(ultimo, resto[mejor])) mejor = i
    orden.push(resto.splice(mejor, 1)[0])
  }
  return [...orden, ...sinUbic]
}

export function distanciaTotalKm(trabajos: Trabajo[]): number {
  const c = trabajos.filter((t) => t.latitud != null && t.longitud != null)
  let d = 0
  for (let i = 1; i < c.length; i++) d += distanciaKm(c[i - 1], c[i])
  return d
}
