import { BarChart3, BadgeCheck, CheckCircle2, Megaphone, MonitorSmartphone, PauseCircle, QrCode, Repeat, Store, Tv } from 'lucide-react'
import { QRCodeSVG } from 'qrcode.react'
import { useState, type FormEvent, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { Ribbons, Wordmark } from '../components/Brand'
import { PARTNERS } from '../config/domains'
import './Login.css'
import './Partners.css'

type Kind = 'anunciante' | 'revendedor'
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Landing de flowplay.com.br/parceiros (FlowDomains.PARTNERS), destino do QR do Pause Ad.
 * O texto comercial é um ponto de partida: revise condições e promessas com o time comercial.
 */
export function Partners() {
  const [kind, setKind] = useState<Kind>('anunciante')

  const pick = (k: Kind) => {
    setKind(k)
    document.getElementById('contato')?.scrollIntoView({ behavior: 'smooth' })
  }

  return (
    <div className="partners">
      <header className="pt-header">
        <Link to="/" aria-label="Flow Play">
          <Wordmark size={18} />
        </Link>
        <nav className="pt-nav" aria-label="Seções">
          <a href="#anunciantes">Anunciantes</a>
          <a href="#revendedores">Revendedores</a>
          <a href="#como-funciona">Como funciona</a>
        </nav>
        <a href="#contato" className="btn btn-primary btn-sm">
          Fale com a gente
        </a>
      </header>

      <section className="pt-hero">
        <Ribbons />
        <span className="eyebrow">Flow Play Parceiros</span>
        <h1 className="display pt-title">
          Seja um Revendedor
          <br />
          <span className="gradient-text">ou Anuncie.</span>
        </h1>
        <p className="pt-lead">
          Leve filmes, séries e TV ao vivo para os seus clientes, ou coloque a sua marca na tela cheia
          no único momento em que o espectador está olhando para a tela sem pressa: a pausa.
        </p>
        <div className="hero-actions pt-hero-actions">
          <button className="btn btn-kinetic" onClick={() => pick('anunciante')}>
            <Megaphone size={20} /> Quero anunciar
          </button>
          <button className="btn btn-glass gborder" onClick={() => pick('revendedor')}>
            <Store size={20} /> Quero revender
          </button>
        </div>
      </section>

      <section className="pt-tracks">
        <article id="anunciantes" className="pt-track gborder">
          <span className="pt-track-icon kinetic">
            <Megaphone size={26} />
          </span>
          <h2>Para anunciantes</h2>
          <p>O Pause Ad aparece só quando a pessoa decide pausar. Nada de interromper o filme ou o jogo.</p>
          <ul>
            <li><PauseCircle size={18} /> Tela cheia na TV, no celular e no navegador</li>
            <li><QrCode size={18} /> QR Code direto para o seu site, com UTM por campanha</li>
            <li><Repeat size={18} /> Limite de frequência por espectador: sua marca não cansa</li>
            <li><BarChart3 size={18} /> Relatório de impressões, fechamentos e cliques</li>
            <li><BadgeCheck size={18} /> Selo “Publicidade” sempre visível, como pede o CONAR</li>
          </ul>
          <button className="btn btn-primary btn-sm" onClick={() => pick('anunciante')}>
            Montar uma campanha
          </button>
        </article>

        <article id="revendedores" className="pt-track gborder">
          <span className="pt-track-icon violet">
            <Store size={26} />
          </span>
          <h2>Para revendedores</h2>
          <p>Provedores de internet, lojas e integradores: ofereçam o Flow Play como parte do seu pacote.</p>
          <ul>
            <li><Tv size={18} /> Filmes, séries e TV ao vivo em um só app</li>
            <li><MonitorSmartphone size={18} /> Apps para Android TV, celular e navegador</li>
            <li><BadgeCheck size={18} /> Material de venda e suporte do time Nexus Flow</li>
            <li><BarChart3 size={18} /> Condições comerciais apresentadas pelo nosso time</li>
          </ul>
          <button className="btn btn-primary btn-sm" onClick={() => pick('revendedor')}>
            Quero ser revendedor
          </button>
        </article>
      </section>

      <section id="como-funciona" className="pt-how">
        <div className="pt-how-copy">
          <span className="eyebrow">Como funciona o Pause Ad</span>
          <h2 className="pt-h2">A pausa vira vitrine.</h2>
          <ol className="pt-steps">
            <li>
              <strong>O espectador pausa.</strong> O vídeo encolhe para um mini-player no canto, sem perder o lugar.
            </li>
            <li>
              <strong>Sua campanha ocupa a tela.</strong> Título, chamada e o QR Code do seu link, em tela cheia.
            </li>
            <li>
              <strong>Ele escolhe.</strong> Aponta a câmera para o QR, fecha o anúncio ou volta pelo ▶ do mini-player.
            </li>
          </ol>
        </div>
        <PauseAdPreview />
      </section>

      <ContactForm kind={kind} onKindChange={setKind} />

      <footer className="home-footer">
        <span>© {new Date().getFullYear()} Flow Play • Uma divisão Nexus Flow</span>
        <Link to="/">Voltar para o Flow Play</Link>
      </footer>
    </div>
  )
}

/** Miniatura estática da Tela de Pausa, para explicar o formato. */
function PauseAdPreview() {
  return (
    <div className="pt-preview" aria-label="Exemplo da Tela de Pausa" role="img">
      <div className="pt-preview-screen">
        <span className="pt-pv-close">✕ Fechar anúncio</span>
        <span className="pt-pv-brand">SUA MARCA</span>
        <span className="pt-pv-headline">
          SUA CAMPANHA
          <br />
          EM TELA CHEIA.
        </span>
        <span className="pt-pv-mini">
          <span className="pt-pv-play">▶</span>
        </span>
        <span className="pt-pv-partner">
          <span>
            <b>Saiba mais</b>
            <i>suamarca.com.br</i>
          </span>
          <span className="pt-pv-qr">
            <QRCodeSVG value={PARTNERS} size={64} />
          </span>
        </span>
        <span className="pt-pv-ad">Publicidade</span>
      </div>
    </div>
  )
}

function ContactForm({ kind, onKindChange }: { kind: Kind; onKindChange: (k: Kind) => void }) {
  const [form, setForm] = useState({ name: '', company: '', email: '', phone: '', city: '', message: '', consent: false })
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [sent, setSent] = useState(false)
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [k]: e.target.value }))

  const submit = (e: FormEvent) => {
    e.preventDefault()
    const errs: Record<string, string> = {}
    if (form.name.trim().length < 2) errs.name = 'Conte seu nome.'
    if (form.company.trim().length < 2) errs.company = 'Informe a empresa.'
    if (!EMAIL_RE.test(form.email.trim())) errs.email = 'Digite um e-mail válido.'
    if (!form.consent) errs.consent = 'Precisamos do seu aceite para entrar em contato.'
    setErrors(errs)
    if (Object.keys(errs).length) return
    // TODO: enviar para o CRM/endpoint de leads. Na demonstração nada sai do navegador.
    setSent(true)
  }

  return (
    <section id="contato" className="pt-contact">
      <div className="pt-contact-card gborder">
        {sent ? (
          <div className="pt-sent" role="status">
            <CheckCircle2 size={48} />
            <h2>Recebemos seu contato, {form.name.split(' ')[0]}!</h2>
            <p>
              Nosso time de {kind === 'anunciante' ? 'publicidade' : 'canais'} vai responder no e-mail <b>{form.email}</b>.
            </p>
            <button className="btn btn-glass gborder btn-sm" onClick={() => setSent(false)}>
              Enviar outro contato
            </button>
          </div>
        ) : (
          <form onSubmit={submit} noValidate>
            <h2 className="pt-h2">Fale com a gente</h2>
            <div className="pt-kind" role="radiogroup" aria-label="Tipo de parceria">
              {(['anunciante', 'revendedor'] as Kind[]).map((k) => (
                <button
                  key={k}
                  type="button"
                  role="radio"
                  aria-checked={kind === k}
                  className={`group-pill ${kind === k ? 'on' : ''}`}
                  onClick={() => onKindChange(k)}
                >
                  {k === 'anunciante' ? <Megaphone size={17} /> : <Store size={17} />}
                  {k === 'anunciante' ? 'Quero anunciar' : 'Quero revender'}
                </button>
              ))}
            </div>
            <div className="pt-grid">
              <Field label="Nome" error={errors.name}>
                <input value={form.name} onChange={set('name')} autoComplete="name" aria-invalid={!!errors.name} />
              </Field>
              <Field label="Empresa" error={errors.company}>
                <input value={form.company} onChange={set('company')} autoComplete="organization" aria-invalid={!!errors.company} />
              </Field>
              <Field label="E-mail" error={errors.email}>
                <input type="email" value={form.email} onChange={set('email')} autoComplete="email" aria-invalid={!!errors.email} />
              </Field>
              <Field label="WhatsApp (opcional)">
                <input type="tel" value={form.phone} onChange={set('phone')} autoComplete="tel" placeholder="(11) 90000-0000" />
              </Field>
              <Field label="Cidade / UF (opcional)" wide>
                <input value={form.city} onChange={set('city')} autoComplete="address-level2" />
              </Field>
              <Field label={kind === 'anunciante' ? 'Conte sobre a campanha (opcional)' : 'Conte sobre a sua operação (opcional)'} wide>
                <textarea value={form.message} onChange={set('message')} />
              </Field>
            </div>
            <label className="pt-consent">
              <input
                type="checkbox"
                checked={form.consent}
                onChange={(e) => setForm((f) => ({ ...f, consent: e.target.checked }))}
                aria-invalid={!!errors.consent}
              />
              <span>Aceito que a Nexus Flow use estes dados para responder a este contato.</span>
            </label>
            {errors.consent && <small className="field-error">{errors.consent}</small>}
            <button type="submit" className="btn btn-kinetic pt-submit">
              Enviar
            </button>
          </form>
        )}
      </div>
    </section>
  )
}

function Field({ label, error, wide, children }: { label: string; error?: string; wide?: boolean; children: ReactNode }) {
  return (
    <label className={`field ${wide ? 'wide' : ''}`}>
      <span>{label}</span>
      {children}
      {error && <small className="field-error">{error}</small>}
    </label>
  )
}
