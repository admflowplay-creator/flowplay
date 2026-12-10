import { useState, type CSSProperties, type ReactNode } from 'react'

const PALETTE = ['#FF5500', '#FF007A', '#6800FF']

function hash(s: string) {
  let h = 0
  for (let i = 0; i < s.length; i++) h = (Math.imul(31, h) + s.charCodeAt(i)) | 0
  return h & 0x7fffffff
}

function mix(hex: string, target: string, t: number) {
  const p = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16))
  const a = p(hex)
  const b = p(target)
  return `rgb(${a.map((v, i) => Math.round(v + (b[i] - v) * t)).join(',')})`
}

/** Placeholder determinístico na paleta Liquid Kinetic (igual ao placeholderBrush do :core). */
export function placeholderGradient(seed: string) {
  const h = hash(seed)
  const c1 = mix(PALETTE[h % 3], '#181620', 0.45)
  const c2 = mix(PALETTE[Math.floor(h / 3) % 3], '#09090F', 0.82)
  return `linear-gradient(135deg, ${c1}, ${c2})`
}

interface Props {
  url?: string
  seed: string
  alt?: string
  className?: string
  style?: CSSProperties
  /** Ponto focal do recorte (object-position), ex.: "70% 40%". */
  focus?: string
  eager?: boolean
  children?: ReactNode
}

/**
 * Arte de capa com fade-in. Enquanto carrega (ou sem URL), mostra o degradê da marca:
 * nunca um "buraco preto".
 */
export function Artwork({ url, seed, alt = '', className, style, focus, eager, children }: Props) {
  const [loaded, setLoaded] = useState(false)
  return (
    <div className={className} style={{ background: placeholderGradient(seed), ...style }}>
      {url && (
        <img
          src={url}
          alt={alt}
          loading={eager ? 'eager' : 'lazy'}
          decoding="async"
          onLoad={() => setLoaded(true)}
          className="art-img"
          style={{ objectPosition: focus, opacity: loaded ? 1 : 0 }}
        />
      )}
      {children}
    </div>
  )
}
