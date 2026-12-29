import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { clearCsrfToken, fetchCsrfToken, postForm } from '../lib/api';
import NotificationsModal from './NotificationsModal';
import BrandLogo from './BrandLogo';

export default function Navbar() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const { isAuthenticated, unreadCount, refreshAuth, setFlash } = useAuth();
  const [navOpen, setNavOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);

  const isCurrent = (paths) => (paths.includes(pathname) ? 'page' : undefined);

  const handleLogout = async (e) => {
    e.preventDefault();
    try {
      await postForm('/logout', {});
    } catch {
      // Proceed to refresh state and navigate regardless
    }
    clearCsrfToken();
    await fetchCsrfToken(true);
    await refreshAuth();
    setFlash({ message: 'You have been logged out.', category: 'info' });
    navigate('/index?logout=true');
  };

  return (
    <nav className="navbar navbar-expand-lg navbar-theme" aria-label="Main navigation">
      <div className="container-fluid">
        <Link className="navbar-brand d-inline-flex align-items-center gap-2" to="/index">
          <BrandLogo size={28} />
          <span>FinBuddy</span>
        </Link>
        <button
          className="navbar-toggler"
          type="button"
          aria-controls="spendeeNav"
          aria-expanded={navOpen}
          aria-label="Toggle navigation"
          onClick={() => setNavOpen((v) => !v)}
        >
          <span className="navbar-toggler-icon" />
        </button>
        <div
          className={`collapse navbar-collapse justify-content-end${navOpen ? ' show' : ''}`}
          id="spendeeNav"
        >
          <div className="d-flex flex-wrap align-items-center gap-2 mt-2 mt-lg-0">
            <Link
              className="btn btn-sm btn-outline-light"
              to="/index"
              aria-current={isCurrent(['/', '/index'])}
              onClick={() => setNavOpen(false)}
            >
              Home
            </Link>

            {isAuthenticated && (
              <>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/dashboard"
                  aria-current={isCurrent(['/dashboard'])}
                  onClick={() => setNavOpen(false)}
                >
                  Dashboard
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/transactions"
                  aria-current={isCurrent(['/transactions'])}
                  onClick={() => setNavOpen(false)}
                >
                  Transactions
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/budgets"
                  aria-current={isCurrent(['/budgets'])}
                  onClick={() => setNavOpen(false)}
                >
                  Budgets
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/goals"
                  aria-current={isCurrent(['/goals'])}
                  onClick={() => setNavOpen(false)}
                >
                  Goals
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/recurring"
                  aria-current={isCurrent(['/recurring'])}
                  onClick={() => setNavOpen(false)}
                >
                  Recurring
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/groups"
                  aria-current={isCurrent(['/groups'])}
                  onClick={() => setNavOpen(false)}
                >
                  Groups
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/reports"
                  aria-current={isCurrent(['/reports'])}
                  onClick={() => setNavOpen(false)}
                >
                  Reports
                </Link>
                <Link
                  className="btn btn-sm btn-outline-light"
                  to="/settings"
                  aria-current={isCurrent(['/settings', '/edit_details'])}
                  onClick={() => setNavOpen(false)}
                >
                  Settings
                </Link>

                <button
                  type="button"
                  className="btn btn-sm btn-outline-light position-relative"
                  aria-label="View notifications"
                  onClick={() => setNotifOpen(true)}
                >
                  &#128276;
                  <span
                    id="nav-notif-badge"
                    className={`position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger${
                      unreadCount === 0 ? ' d-none' : ''
                    }`}
                  >
                    {unreadCount}
                  </span>
                </button>

                <form onSubmit={handleLogout} className="d-inline m-0">
                  <button type="submit" className="btn btn-sm btn-danger">
                    Logout
                  </button>
                </form>
              </>
            )}

            {!isAuthenticated && (
              <Link className="btn btn-sm btn-outline-light" to="/login">
                Login
              </Link>
            )}
          </div>
        </div>
      </div>

      {isAuthenticated && (
        <NotificationsModal open={notifOpen} onClose={() => setNotifOpen(false)} />
      )}
    </nav>
  );
}
