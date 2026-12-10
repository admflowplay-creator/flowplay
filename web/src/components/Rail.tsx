import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useRef, type ReactNode } from 'react'
import './Rail.css'

/** Fileira horizontal com título e setas (mouse); teclado e toque rolam nativamente. */
export function Rail({ title, children, id }: { title: ReactNode; children: ReactNode; id?: string }) {
  const ref = useRef<HTMLDivElement>(null)
  const scroll = (dir: number) => ref.current?.scrollBy({ left: dir * ref.current.clientWidth * 0.8, behavior: 'smooth' })
  return (
    <section className="rail" aria-labelledby={id}>
      <h2 className="rail-title" id={id}>
        {title}
      </h2>
      <div className="rail-viewport">
        <button className="rail-arrow left" onClick={() => scroll(-1)} aria-label="Anteriores" tabIndex={-1}>
          <ChevronLeft size={28} />
        </button>
        <div className="rail-track" ref={ref}>
          {children}
        </div>
        <button className="rail-arrow right" onClick={() => scroll(1)} aria-label="Próximos" tabIndex={-1}>
          <ChevronRight size={28} />
        </button>
      </div>
    </section>
  )
}
