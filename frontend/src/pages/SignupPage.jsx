import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import FlashAlert from '../components/FlashAlert';
import BrandLogo from '../components/BrandLogo';
import { useAuth } from '../context/AuthContext';
import { clearCsrfToken, fetchCsrfToken, postForm } from '../lib/api';

export default function SignupPage() {
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();
  const { isAuthenticated, refreshAuth, flash, setFlash, clearFlash } = useAuth();

  useEffect(() => {
    document.title = 'Sign Up — FinBuddy';
  }, []);

  useEffect(() => {
    if (isAuthenticated) {
      navigate('/index', { replace: true });
    }
  }, [isAuthenticated, navigate]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    clearFlash();
    setSubmitting(true);
    try {
      const res = await postForm('/signup', { username, email, password });
      if (res.status === 403) {
        setFlash({
          message: 'Sign up blocked (403 Forbidden): missing CSRF token from Spring Security backend.',
          category: 'danger',
        });
        return;
      }
      if (!res.ok || (res.url && res.url.includes('/signup'))) {
        setFlash({
          message: 'Sign up failed. Please check your details or try another username/email.',
          category: 'danger',
        });
        return;
      }
      clearCsrfToken();
      await fetchCsrfToken(true);
      await refreshAuth();
      navigate('/userdetails');
    } catch {
      setFlash({
        message: 'Sign up failed. Please try again.',
        category: 'danger',
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <FlashAlert
        message={flash?.message}
        category={flash?.category}
        onClose={clearFlash}
        style={{ maxWidth: '336px' }}
      />

      <p className="brand-title d-inline-flex align-items-center justify-content-center gap-2">
        <BrandLogo size={38} />
        <span>Join FinBuddy</span>
      </p>
      <div className="container fade-in hover-lift" role="main">
        <h2>Create account</h2>
        <form onSubmit={handleSubmit} aria-label="Sign up form" className="signup-form">
          <div className="mb-4">
            <label htmlFor="username" className="visually-hidden">
              Username
            </label>
            <input
              type="text"
              className="form-control"
              id="username"
              name="username"
              placeholder="Username"
              autoComplete="username"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck={false}
              required
              pattern="^[A-Za-z0-9_]+$"
              title="Only letters, numbers, and underscores"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </div>
          <div className="mb-4">
            <label htmlFor="email" className="visually-hidden">
              Email
            </label>
            <input
              type="email"
              className="form-control"
              id="email"
              name="email"
              placeholder="Email"
              autoComplete="email"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck={false}
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>
          <div className="mb-4">
            <label htmlFor="password" className="visually-hidden">
              Password
            </label>
            <input
              type="password"
              className="form-control"
              id="password"
              name="password"
              placeholder="Password"
              autoComplete="new-password"
              required
              pattern="^(?=.*\d)(?=.*[^A-Za-z0-9]).{8,}$"
              title="At least 8 chars, one digit, and one special character"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>
          <button
            type="submit"
            id="signup-btn"
            className="btn btn-primary"
            disabled={submitting}
          >
            Sign up
          </button>
        </form>
        <p className="text-center mt-3" style={{ color: 'var(--color-text-muted)' }}>
          Already have an account? <Link to="/login">Login</Link>
        </p>
      </div>
    </div>
  );
}
