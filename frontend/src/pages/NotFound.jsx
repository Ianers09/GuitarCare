import { Link, useNavigate } from "react-router-dom";
import { ArrowLeft, Home } from "../components/icons";

export default function NotFound() {
  const navigate = useNavigate();
  return (
    <main className="notfound">
      <div className="notfound-strings" aria-hidden="true">
        {[0, 1, 2, 3, 4, 5].map((i) => <span key={i} style={{ "--s": i }} />)}
      </div>
      <div className="notfound-card animate-in">
        <span className="notfound-code">404</span>
        <h1>This page is out of tune.</h1>
        <p>The page you're looking for doesn't exist or has moved.</p>
        <div className="notfound-actions">
          <button className="btn btn-ghost" onClick={() => navigate(-1)}><ArrowLeft size={16} /> Go back</button>
          <Link className="btn btn-primary" to="/dashboard"><Home size={16} /> Back to GuitarCare</Link>
        </div>
      </div>
    </main>
  );
}
