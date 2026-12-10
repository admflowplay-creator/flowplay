import { useEffect } from 'react'

/**
 * Navegação D-pad / setas do teclado no conteúdo (estilo tvOS):
 * - ↑/↓ vão para a fileira de cima/baixo, no item mais próximo na horizontal;
 * - ←/→ andam dentro da mesma fileira;
 * - ↑ na primeira fileira devolve o foco ao Dock.
 * Componentes que tratam as próprias setas (hero, prévia do card) chamam preventDefault e têm prioridade.
 */
const FOCUSABLE = 'a[href], button:not([disabled]), select, [tabindex]:not([tabindex="-1"])'
const ARROWS = new Set(['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'])
export const CONTENT_ID = 'conteudo'

function candidates(root: HTMLElement, from: HTMLElement) {
  return [...root.querySelectorAll<HTMLElement>(FOCUSABLE)].filter((el) => {
    if (el === from || el.tabIndex < 0 || el.dataset.navSkip !== undefined || el.closest('[aria-hidden="true"], [inert]')) return false
    const r = el.getBoundingClientRect()
    return r.width > 0 && r.height > 0
  })
}

const BAND = 32

export function findNext(from: HTMLElement, key: string, root: HTMLElement): HTMLElement | null {
  const cur = from.getBoundingClientRect()
  const cx = cur.left + cur.width / 2
  const cy = cur.top + cur.height / 2
  const list = candidates(root, from).map((el) => ({ el, r: el.getBoundingClientRect() }))
  const byDx = (a: { r: DOMRect }, b: { r: DOMRect }) =>
    Math.abs(a.r.left + a.r.width / 2 - cx) - Math.abs(b.r.left + b.r.width / 2 - cx)

  if (key === 'ArrowDown') {
    const below = list.filter((c) => c.r.top >= cur.bottom - 6)
    if (!below.length) return null
    const rowTop = Math.min(...below.map((c) => c.r.top))
    return below.filter((c) => c.r.top <= rowTop + BAND).sort(byDx)[0].el
  }
  if (key === 'ArrowUp') {
    const above = list.filter((c) => c.r.bottom <= cur.top + 6)
    if (!above.length) return null
    const rowBottom = Math.max(...above.map((c) => c.r.bottom))
    return above.filter((c) => c.r.bottom >= rowBottom - BAND).sort(byDx)[0].el
  }
  // ←/→: só na mesma fileira (centro vertical dentro do item atual).
  const right = key === 'ArrowRight'
  const row = list.filter((c) => {
    const ccy = c.r.top + c.r.height / 2
    const ccx = c.r.left + c.r.width / 2
    return ccy >= cur.top && ccy <= cur.bottom && Math.abs(ccy - cy) < cur.height && (right ? ccx > cur.right - 4 : ccx < cur.left + 4)
  })
  row.sort((a, b) => (right ? a.r.left - b.r.left : b.r.right - a.r.right))
  return row[0]?.el ?? null
}

/** Foca o item ativo do Dock (e volta ao topo da página). */
export function focusDock() {
  const el =
    document.querySelector<HTMLElement>('.dock-item[aria-current="page"]') ?? document.querySelector<HTMLElement>('.dock-item')
  el?.focus({ preventScroll: true })
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

/** Entra no conteúdo da página: o item marcado com data-nav-entry, senão o primeiro focável visível. */
export function focusContent() {
  const root = document.getElementById(CONTENT_ID)
  if (!root) return
  const entry = root.querySelector<HTMLElement>('[data-nav-entry]')
  const target = entry ?? candidates(root, root)[0]
  if (!target) return
  target.focus({ preventScroll: true })
  target.scrollIntoView({ block: 'nearest', inline: 'nearest', behavior: 'smooth' })
}

export function useSpatialNav() {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.defaultPrevented || e.altKey || e.ctrlKey || e.metaKey || e.shiftKey || !ARROWS.has(e.key)) return
      if (document.querySelector('[aria-modal="true"]')) return
      const root = document.getElementById(CONTENT_ID)
      const t = document.activeElement as HTMLElement | null
      if (!root || !t || !root.contains(t) || /INPUT|TEXTAREA|SELECT/.test(t.tagName)) return
      const next = findNext(t, e.key, root)
      if (next) {
        e.preventDefault()
        next.focus({ preventScroll: true })
        const vertical = e.key === 'ArrowUp' || e.key === 'ArrowDown'
        next.scrollIntoView({ block: vertical ? 'center' : 'nearest', inline: 'nearest', behavior: 'smooth' })
      } else if (e.key === 'ArrowUp') {
        e.preventDefault()
        focusDock()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [])
}
