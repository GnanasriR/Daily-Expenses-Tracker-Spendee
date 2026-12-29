import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import FlashAlert from '../components/FlashAlert';
import BrandLogo from '../components/BrandLogo';
import { useAuth } from '../context/AuthContext';
import { clearCsrfToken, fetchCsrfToken, postForm } from '../lib/api';

export default function LoginPage() {
  const [usernameOrEmail, setUsernameOrEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { isAuthenticated, refreshAuth, flash, setFlash, clearFlash } = useAuth();

  useEffect(() => {
    document.title = 'Login — FinBuddy';
  }, []);

  useEffect(() => {
    if (isAuthenticated) {
      navigate('/index', { replace: true });
    }
  }, [isAuthenticated, navigate]);

  useEffect(() => {
    if (searchParams.get('error') !== null) {
      setFlash({
        message: 'Login Failed. Please check your username/email and password.',
        category: 'danger',
      });
    }
  }, [searchParams, setFlash]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    clearFlash();
    setSubmitting(true);
    try {
      const res = await postForm('/login', {
        username_or_email: usernameOrEmail,
        password,
      });
      if (res.status === 403) {
        setFlash({
          message: 'Login blocked (403 Forbidden): missing CSRF token from Spring Security backend.',
          category: 'danger',
        });
        return;
      }
      if (!res.ok || (res.url && res.url.includes('error=true'))) {
        setFlash({
          message: 'Login Failed. Please check your username/email and password.',
          category: 'danger',
        });
        return;
      }
      clearCsrfToken();
      await fetchCsrfToken(true);
      const authed = await refreshAuth();
      if (!authed) {
        setFlash({
          message: 'Login Failed. Please check your username/email and password.',
          category: 'danger',
        });
        return;
      }
      setFlash({
        message: `Welcome back, ${usernameOrEmail}!`,
        category: 'success',
      });
      navigate('/index?login=true');
    } catch {
      setFlash({
        message: 'Login Failed. Please check your username/email and password.',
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
        <span>Welcome to FinBuddy</span>
      </p>
      <div className="container fade-in hover-lift" role="main">
        <h2>Login</h2>
        <form onSubmit={handleSubmit} aria-label="Login form">
          <div className="mb-3">
            <label htmlFor="username_or_email" className="visually-hidden">
              Username or email
            </label>
            <input
              type="text"
              className="form-control"
              id="username_or_email"
              name="username_or_email"
              placeholder="Username or email"
              autoComplete="username"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck={false}
              value={usernameOrEmail}
              onChange={(e) => setUsernameOrEmail(e.target.value)}
              required
            />
          </div>
          <div className="mb-3">
            <label htmlFor="password" className="visually-hidden">
              Password
            </label>
            <input
              type="password"
              className="form-control"
              id="password"
              name="password"
              placeholder="Password"
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </div>
          <button
            type="submit"
            id="login-btn"
            className="btn btn-primary"
            disabled={submitting}
          >
            Login
          </button>
        </form>
        <p className="text-center mt-3" style={{ color: 'var(--color-text-muted)' }}>
          Don&apos;t have an account? <Link to="/signup">Sign up</Link>
        </p>
      </div>
    </div>
  );
}
