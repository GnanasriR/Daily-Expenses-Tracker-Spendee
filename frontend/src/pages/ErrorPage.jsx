import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';

export default function ErrorPage({
  status = 404,
  error = 'Not Found',
  message = '',
}) {
  useEffect(() => {
    document.title = 'Page Error — FinBuddy';
  }, []);

  const bodyText =
    status === 404
      ? 'The page you requested could not be found.'
      : message || 'An unexpected error occurred.';

  return (
    <>
      <Navbar />

      <div className="page-wrap">
        <div className="main-card text-center" role="main">
          <header className="page-header">
            <h2>{status ? `Error ${status}` : 'Something went wrong'}</h2>
            <span className="date-badge">{error || 'Unexpected Error'}</span>
          </header>
          <p className="text-muted mb-4">{bodyText}</p>
          <div className="d-flex justify-content-center gap-2 flex-wrap">
            <Link to="/index" className="btn btn-primary">
              Go to Home
            </Link>
            <Link to="/dashboard" className="btn btn-secondary">
              View Dashboard
            </Link>
          </div>
        </div>
      </div>
    </>
  );
}
