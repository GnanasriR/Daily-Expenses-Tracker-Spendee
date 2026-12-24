import { useCallback, useEffect, useState } from 'react';
import Modal from './Modal';
import { apiFetch } from '../lib/api';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export default function NotificationsModal({ open, onClose }) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const { setUnreadCount } = useAuth();
  const { showToast } = useToast();

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await apiFetch('/api/notifications');
      setItems(data.notifications || []);
      setUnreadCount(Number(data.unreadCount || 0));
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [setUnreadCount]);

  useEffect(() => {
    if (open) {
      loadNotifications();
    }
  }, [open, loadNotifications]);

  const handleMarkRead = async (id) => {
    try {
      await apiFetch(`/api/notifications/${id}/read`, { method: 'POST' });
      await loadNotifications();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleMarkAll = async () => {
    try {
      await apiFetch('/api/notifications/read-all', { method: 'POST' });
      await loadNotifications();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      id="notificationsModal"
      title="Notifications & Alerts"
      scrollable
      footer={
        <div className="d-flex justify-content-between w-100">
          <button
            type="button"
            id="mark-all-notifs-btn"
            className="btn btn-sm btn-outline-secondary"
            onClick={handleMarkAll}
          >
            Mark all read
          </button>
          <button
            type="button"
            className="btn btn-primary btn-compact"
            onClick={onClose}
          >
            Close
          </button>
        </div>
      }
    >
      <div className="modal-body p-0">
        <div id="notifications-modal-list" className="list-group list-group-flush">
          {loading && (
            <div className="text-center py-4 text-muted">
              <div
                className="spinner-border spinner-border-sm me-2"
                role="status"
                aria-hidden="true"
              />
              <span>Loading...</span>
            </div>
          )}
          {!loading && error && (
            <div className="alert alert-danger mb-0">{error}</div>
          )}
          {!loading && !error && items.length === 0 && (
            <div className="empty-state py-4">
              <div className="empty-state__icon" aria-hidden="true">
                &#128276;
              </div>
              <p>
                No notifications yet. Budget alerts and recurring reminders
                appear here.
              </p>
            </div>
          )}
          {!loading &&
            !error &&
            items.map((n) => {
              const badgeClass =
                n.severity === 'DANGER'
                  ? 'bg-danger'
                  : n.severity === 'WARNING'
                  ? 'bg-warning text-dark'
                  : n.severity === 'SUCCESS'
                  ? 'bg-success'
                  : 'bg-secondary';
              const unreadClass = n.read
                ? 'opacity-75'
                : 'border-start border-4 border-primary';
              const created = (n.createdAt || '')
                .replace('T', ' ')
                .substring(0, 16);
              return (
                <div
                  key={n.id}
                  className={`list-group-item ${unreadClass} d-flex justify-content-between align-items-start gap-2`}
                >
                  <div>
                    <div className="d-flex align-items-center gap-2 mb-1">
                      <span className={`badge ${badgeClass}`}>{n.severity}</span>
                      <strong style={{ color: 'var(--color-navy)' }}>
                        {n.title}
                      </strong>
                    </div>
                    <div className="small" style={{ color: 'var(--color-text)' }}>
                      {n.message}
                    </div>
                    <div className="text-muted" style={{ fontSize: '0.75rem' }}>
                      {created}
                    </div>
                  </div>
                  {!n.read && (
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-primary flex-shrink-0"
                      onClick={() => handleMarkRead(n.id)}
                    >
                      Mark read
                    </button>
                  )}
                </div>
              );
            })}
        </div>
      </div>
    </Modal>
  );
}
