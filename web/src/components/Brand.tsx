import { useId, useMemo } from 'react'
import './Brand.css'

/** Símbolo oficial Flow Play ("F" + play), SVG da marca 256x256. */
export function FlowSymbol({ size = 40, className }: { size?: number; className?: string }) {
  const uid = useId().replace(/:/g, '')
  const id = (n: string) => `${uid}-${n}`
  return (
    <svg
      viewBox="40 24 192 208"
      width={size}
      height={(size * 208) / 192}
      className={className}
      fill="none"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id={id('m')} x1="48" y1="36" x2="216" y2="218" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#FF5500" />
          <stop offset=".52" stopColor="#FF007A" />
          <stop offset="1" stopColor="#6800FF" />
        </linearGradient>
        <linearGradient id={id('t')} x1="52" y1="34" x2="196" y2="112" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#FF7A00" />
          <stop offset=".55" stopColor="#FF5500" />
          <stop offset="1" stopColor="#FF007A" />
        </linearGradient>
        <linearGradient id={id('b')} x1="68" y1="224" x2="220" y2="128" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#6800FF" />
          <stop offset=".55" stopColor="#B800B5" />
          <stop offset="1" stopColor="#FF5500" />
        </linearGradient>
        <linearGradient id={id('d')} x1="68" y1="114" x2="162" y2="146" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#FF007A" />
          <stop offset="1" stopColor="#FF5500" />
        </linearGradient>
        <linearGradient id={id('f')} x1="78" y1="74" x2="132" y2="124" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#09090F" stopOpacity=".38" />
          <stop offset="1" stopColor="#09090F" stopOpacity="0" />
        </linearGradient>
      </defs>
      <path
        d="M84 222C68 230 52 218 52 200L52 174C52 184 62 190 74 184L176 134C186 129 186 121 176 116L112 82L134 62L208 102C228 113 228 141 208 152L84 222Z"
        fill={`url(#${id('b')})`}
      />
      <path
        d="M52 72C52 46 72 30 98 34L112 36C92 40 84 54 84 74L84 198C84 214 70 226 56 218C53 216 52 211 52 204Z"
        fill={`url(#${id('m')})`}
      />
      <path
        d="M52 74C52 46 76 28 106 34C132 39 156 54 182 46C190 43 196 52 190 60C174 82 144 86 114 78C96 73 84 79 84 94L52 94Z"
        fill={`url(#${id('t')})`}
      />
      <path
        d="M78 112L142 112C154 112 162 119 162 128C162 137 154 144 142 144L84 144L84 166L52 166L52 130C52 119 62 112 78 112Z"
        fill={`url(#${id('d')})`}
      />
      <path d="M84 82L124 88L112 104L84 96Z" fill={`url(#${id('f')})`} />
    </svg>
  )
}

/** Logo principal: símbolo + "FLOW PLAY" + "NEXUS FLOW DIVISION". */
export function Wordmark({ size = 20, division = true }: { size?: number; division?: boolean }) {
  return (
    <span className="wordmark" style={{ fontSize: size }}>
      <FlowSymbol size={size * 1.5} />
      <span className="wordmark-text">
        <span className="wordmark-name">FLOW PLAY</span>
        {division && <span className="wordmark-division">NEXUS FLOW DIVISION</span>}
      </span>
    </span>
  )
}

/** Marca d'água discreta no canto do player. */
export function Watermark() {
  return (
    <span className="watermark" aria-hidden="true">
      <FlowSymbol size={22} />
      FLOW PLAY
    </span>
  )
}

/** Ondas "Liquid Kinetic" animadas (splash, login, parceiros). */
export function Ribbons({ className }: { className?: string }) {
  const waves = useMemo(
    () =>
      [
        { amp: 60, y: 300, w: 2.5, o: 0.9, speed: 18, grad: 'a' },
        { amp: 40, y: 330, w: 1.2, o: 0.6, speed: 26, grad: 'b' },
        { amp: 80, y: 280, w: 14, o: 0.12, speed: 34, grad: 'a' },
        { amp: 30, y: 360, w: 1, o: 0.45, speed: 22, grad: 'b' },
      ].map((w, i) => ({ ...w, d: sinePath(w.amp, w.y, 1200, i * 0.9) })),
    [],
  )
  return (
    <div className={`ribbons ${className ?? ''}`} aria-hidden="true">
      <svg viewBox="0 0 2400 600" preserveAspectRatio="none">
        <defs>
          <linearGradient id="rb-a" x1="0" x2="1">
            <stop offset="0" stopColor="#FF5500" />
            <stop offset=".25" stopColor="#FF007A" />
            <stop offset=".5" stopColor="#6800FF" />
            <stop offset=".75" stopColor="#FF007A" />
            <stop offset="1" stopColor="#FF5500" />
          </linearGradient>
          <linearGradient id="rb-b" x1="0" x2="1">
            <stop offset="0" stopColor="#FF007A" />
            <stop offset=".5" stopColor="#6800FF" />
            <stop offset="1" stopColor="#FF007A" />
          </linearGradient>
        </defs>
        {waves.map((w, i) => (
          <path
            key={i}
            d={w.d}
            stroke={`url(#rb-${w.grad})`}
            strokeWidth={w.w}
            strokeOpacity={w.o}
            strokeLinecap="round"
            fill="none"
            style={{ animationDuration: `${w.speed}s` }}
          />
        ))}
      </svg>
    </div>
  )
}

/** Senóide com período = metade da largura: translateX(-50%) fecha o loop sem emenda. */
function sinePath(amp: number, y: number, period: number, phase: number) {
  const pts: string[] = []
  for (let x = 0; x <= period * 2; x += 20) {
    const v = y + amp * Math.sin((x / period) * Math.PI * 2 + phase) + (amp / 3) * Math.sin((x / period) * Math.PI * 4 + phase * 2)
    pts.push(`${x === 0 ? 'M' : 'L'}${x},${v.toFixed(1)}`)
  }
  return pts.join('')
}
