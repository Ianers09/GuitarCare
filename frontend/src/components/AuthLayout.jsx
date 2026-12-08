import { Link } from "react-router-dom";
import { CalendarClock, ImageIcon, ShieldCheck, Wrench } from "lucide-react";
import { BrandMark } from "./WorkspaceLayout";

const FEATURES = [
  { icon: Wrench, text: "Log every setup, string change and repair" },
  { icon: CalendarClock, text: "Plan upcoming care and sync it to Google Calendar" },
  { icon: ImageIcon, text: "Keep photos of each instrument and its service" },
  { icon: ShieldCheck, text: "Private records that only your account can open" },
];

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <div className="auth">
      <section className="auth-art" aria-hidden="true">
        <div className="auth-glow glow-a" />
        <div className="auth-glow glow-b" />
        <Link to="/" className="auth-brand"><BrandMark size={38} /><span>GuitarCare</span></Link>
        <div className="auth-art-copy">
          <span className="eyebrow eyebrow-night">Instrument care, organized</span>
          <h2>Keep every guitar<br /><em>stage-ready.</em></h2>
          <ul className="auth-features">
            {FEATURES.map(({ icon: Icon, text }, i) => (
              <li key={text} className="animate-in" style={{ "--i": i + 2 }}><span><Icon size={16} /></span>{text}</li>
            ))}
          </ul>
        </div>
        <div className="strings">
          {[0, 1, 2, 3, 4, 5].map((i) => <span key={i} style={{ "--s": i }} />)}
        </div>
      </section>

      <section className="auth-panel">
        <div className="auth-card animate-in">
          <Link to="/" className="auth-brand-mobile"><BrandMark size={34} /><span>GuitarCare</span></Link>
          <header className="auth-head">
            <h1>{title}</h1>
            {subtitle && <p>{subtitle}</p>}
          </header>
          {children}
          {footer && <footer className="auth-foot">{footer}</footer>}
        </div>
      </section>
    </div>
  );
}
