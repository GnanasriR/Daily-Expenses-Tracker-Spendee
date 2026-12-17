/* Shared Spendee client utilities (CSRF-aware fetch, formatting, notifications, toasts) */
(function (window) {
  'use strict';

  function getCsrfHeaders() {
    const tokenMeta = document.querySelector('meta[name="_csrf"]');
    const headerMeta = document.querySelector('meta[name="_csrf_header"]');
    const headers = {};
    if (tokenMeta && headerMeta && tokenMeta.content && headerMeta.content) {
      headers[headerMeta.content] = tokenMeta.content;
    }
    return headers;
  }

  async function apiFetch(url, options) {
    const opts = Object.assign({}, options || {});
    const headers = Object.assign(
      { 'Accept': 'application/json' },
      getCsrfHeaders(),
      opts.headers || {}
    );
    if (opts.body && !(opts.body instanceof FormData) && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    opts.headers = headers;

    const res = await fetch(url, opts);
    if (res.status === 204) {
      return null;
    }
    const contentType = res.headers.get('content-type') || '';
    const isJson = contentType.includes('application/json');
    const payload = isJson ? await res.json().catch(() => null) : await res.text().catch(() => '');

    if (!res.ok) {
      const msg = (payload && payload.message) ? payload.message : `Request failed (${res.status})`;
      const err = new Error(msg);
      err.status = res.status;
      err.payload = payload;
      throw err;
    }
    return payload;
  }

  function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatMoney(val, symbol) {
    const sym = symbol || (window.SPENDEE_CURRENCY || '₹');
    const num = Number(val || 0);
    const absStr = Math.abs(num).toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    });
    return (num < 0 ? '-' : '') + sym + absStr;
  }

  function showToast(message, type) {
    const container = document.getElementById('spendee-toast-region');
    if (!container) return;
    const category = type === 'danger' || type === 'error' ? 'danger'
      : type === 'warning' ? 'warning'
      : type === 'success' ? 'success' : 'info';

    const alertEl = document.createElement('div');
    alertEl.className = `alert alert-${category} alert-dismissible fade show shadow-sm mb-2`;
    alertEl.setAttribute('role', 'status');
    alertEl.innerHTML = `<span>${escapeHtml(message)}</span>
      <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>`;
    container.prepend(alertEl);
    setTimeout(() => {
      try {
        if (alertEl.parentNode) {
          alertEl.classList.remove('show');
          setTimeout(() => alertEl.remove(), 200);
        }
      } catch (e) {}
    }, 4500);
  }

  function setLoading(el, isLoading) {
    if (!el) return;
    if (isLoading) {
      el.innerHTML = `<div class="text-center py-4 text-muted">
        <div class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></div>
        <span>Loading...</span>
      </div>`;
    }
  }

  async function loadNotifications() {
    const listEl = document.getElementById('notifications-modal-list');
    const badgeEl = document.getElementById('nav-notif-badge');
    if (!listEl) return;

    setLoading(listEl, true);
    try {
      const data = await apiFetch('/api/notifications');
      const items = data.notifications || [];
      if (badgeEl) {
        if (data.unreadCount > 0) {
          badgeEl.textContent = data.unreadCount;
          badgeEl.classList.remove('d-none');
        } else {
          badgeEl.classList.add('d-none');
        }
      }
      if (!items.length) {
        listEl.innerHTML = `<div class="empty-state py-4">
          <div class="empty-state__icon" aria-hidden="true">&#128276;</div>
          <p>No notifications yet. Budget alerts and recurring reminders appear here.</p>
        </div>`;
        return;
      }
      listEl.innerHTML = items.map(n => {
        const badgeClass = n.severity === 'DANGER' ? 'bg-danger'
          : n.severity === 'WARNING' ? 'bg-warning text-dark'
          : n.severity === 'SUCCESS' ? 'bg-success' : 'bg-secondary';
        const unreadClass = n.read ? 'opacity-75' : 'border-start border-4 border-primary';
        const created = (n.createdAt || '').replace('T', ' ').substring(0, 16);
        return `<div class="list-group-item ${unreadClass} d-flex justify-content-between align-items-start gap-2">
          <div>
            <div class="d-flex align-items-center gap-2 mb-1">
              <span class="badge ${badgeClass}">${escapeHtml(n.severity)}</span>
              <strong style="color: var(--color-navy);">${escapeHtml(n.title)}</strong>
            </div>
            <div class="small" style="color: var(--color-text);">${escapeHtml(n.message)}</div>
            <div class="text-muted" style="font-size: 0.75rem;">${escapeHtml(created)}</div>
          </div>
          ${!n.read ? `<button type="button" class="btn btn-sm btn-outline-primary flex-shrink-0" data-mark-read="${n.id}">Mark read</button>` : ''}
        </div>`;
      }).join('');
    } catch (err) {
      listEl.innerHTML = `<div class="alert alert-danger mb-0">${escapeHtml(err.message)}</div>`;
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    const notifModal = document.getElementById('notificationsModal');
    if (notifModal) {
      notifModal.addEventListener('show.bs.modal', loadNotifications);
    }
    const markAllBtn = document.getElementById('mark-all-notifs-btn');
    if (markAllBtn) {
      markAllBtn.addEventListener('click', async () => {
        try {
          await apiFetch('/api/notifications/read-all', { method: 'POST' });
          await loadNotifications();
        } catch (err) {
          showToast(err.message, 'danger');
        }
      });
    }
    const listEl = document.getElementById('notifications-modal-list');
    if (listEl) {
      listEl.addEventListener('click', async (e) => {
        const btn = e.target.closest('[data-mark-read]');
        if (!btn) return;
        try {
          await apiFetch(`/api/notifications/${btn.dataset.markRead}/read`, { method: 'POST' });
          await loadNotifications();
        } catch (err) {
          showToast(err.message, 'danger');
        }
      });
    }
  });

  window.Spendee = {
    apiFetch,
    escapeHtml,
    formatMoney,
    showToast,
    setLoading,
    loadNotifications
  };
})(window);
