import { useCallback, useEffect, useState } from 'react';
import Navbar from '../components/Navbar';
import ToastRegion from '../components/ToastRegion';
import Modal from '../components/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiFetch, formatMoney, todayIso } from '../lib/api';

function MiniCard({ item, sym, isOverdue, onMarkCleared }) {
  return (
    <div className="col-12 col-md-4">
      <div className={`budget-card ${isOverdue ? 'is-exceeded' : ''} h-100 d-flex flex-column justify-content-between`}>
        <div>
          <div className="d-flex justify-content-between align-items-start mb-1">
            <strong style={{ color: 'var(--color-navy)' }}>
              {item.description}
            </strong>
            <span
              className={`badge ${
                isOverdue
                  ? 'bg-danger'
                  : item.dueToday
                  ? 'bg-warning text-dark'
                  : 'badge-soft-primary'
              }`}
            >
              {isOverdue ? 'Overdue' : item.dueToday ? 'Due Today' : item.frequency}
            </span>
          </div>
          <div className="fs-5 fw-bold" style={{ color: 'var(--color-primary)' }}>
            {formatMoney(item.amount, sym)}
          </div>
          <div className="small text-muted mt-1">
            Due: <strong>{item.nextPaymentDate}</strong> &middot;{' '}
            {item.paymentMethodLabel}
          </div>
        </div>
        <div className="mt-2 pt-2 border-top d-flex justify-content-between align-items-center gap-2">
          {item.clearedThisMonth ? (
            <span className="small text-success fw-semibold">
              Cleared &middot; Available {item.nextClearAvailableDate || '1st of next month'}
            </span>
          ) : (
            <>
              <span className="small text-muted">Not yet cleared</span>
              <button
                type="button"
                className="btn btn-sm btn-success"
                onClick={() => onMarkCleared(item)}
              >
                Mark Cleared
              </button>
            </>
          )}
        </div>
      </div>
    </div>
  );
}

export default function RecurringPage() {
  const { currencySymbol: defaultSymbol } = useAuth();
  const { showToast } = useToast();

  const [categories, setCategories] = useState([]);
  const [data, setData] = useState(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState({
    id: '',
    description: '',
    amount: '',
    frequency: 'MONTHLY',
    categoryId: '',
    paymentMethod: 'UPI',
    startDate: todayIso(),
    nextPaymentDate: todayIso(),
  });

  useEffect(() => {
    document.title = 'Recurring Expenses — FinBuddy';
  }, []);

  const loadCategories = useCallback(async () => {
    try {
      const cats = await apiFetch('/api/categories?type=EXPENSE');
      setCategories(Array.isArray(cats) ? cats : []);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  }, [showToast]);

  const loadRecurring = useCallback(async () => {
    try {
      const res = await apiFetch('/api/recurring');
      setData(res);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  }, [showToast]);

  useEffect(() => {
    loadCategories();
    loadRecurring();
  }, [loadCategories, loadRecurring]);

  const sym = data?.currencySymbol || defaultSymbol;
  const allItems = data?.all || [];
  const overdue = data?.overdue || [];
  const upcoming = data?.upcoming || [];

  const openAdd = () => {
    const today = todayIso();
    setForm({
      id: '',
      description: '',
      amount: '',
      frequency: 'MONTHLY',
      categoryId: categories[0]?.id ? String(categories[0].id) : '',
      paymentMethod: 'UPI',
      startDate: today,
      nextPaymentDate: today,
    });
    setModalOpen(true);
  };

  const openEdit = (r) => {
    setForm({
      id: String(r.id),
      description: r.description,
      amount: String(r.amount),
      frequency: r.frequency,
      categoryId: r.categoryId ? String(r.categoryId) : '',
      paymentMethod: r.paymentMethod,
      startDate: r.startDate,
      nextPaymentDate: r.nextPaymentDate,
    });
    setModalOpen(true);
  };

  const handleMarkCleared = async (item) => {
    try {
      await apiFetch(`/api/recurring/${item.id}/mark-cleared`, {
        method: 'POST',
      });
      showToast(
        `'${item.description}' marked cleared and deducted from monthly income!`,
        'success'
      );
      await loadRecurring();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleToggle = async (id) => {
    try {
      await apiFetch(`/api/recurring/${id}/toggle`, { method: 'PATCH' });
      await loadRecurring();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this recurring expense?')) return;
    try {
      await apiFetch(`/api/recurring/${id}`, { method: 'DELETE' });
      showToast('Schedule deleted.', 'success');
      await loadRecurring();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const body = {
      description: form.description.trim(),
      amount: Number(form.amount),
      categoryId: form.categoryId ? Number(form.categoryId) : null,
      paymentMethod: form.paymentMethod,
      frequency: form.frequency,
      startDate: form.startDate,
      nextPaymentDate: form.nextPaymentDate,
    };
    try {
      if (form.id) {
        await apiFetch(`/api/recurring/${form.id}`, {
          method: 'PUT',
          body: JSON.stringify(body),
        });
        showToast('Schedule updated!', 'success');
      } else {
        await apiFetch('/api/recurring', {
          method: 'POST',
          body: JSON.stringify(body),
        });
        showToast('Schedule created!', 'success');
      }
      setModalOpen(false);
      await loadRecurring();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  return (
    <>
      <Navbar />

      <div className="page-wrap page-wrap--wide">
        <div className="main-card fade-in" role="main">
          <ToastRegion />

          <header className="page-header">
            <h2>Recurring Expenses</h2>
            <span className="date-badge">
              Deducted only when marked cleared &middot; Unpaid moves to Overdue
            </span>
          </header>

          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
            <div className="small fw-bold" style={{ color: 'var(--color-navy)' }}>
              Estimated Monthly Commitment:{' '}
              <span id="rec-monthly-total">
                {data ? formatMoney(data.monthlyEstimatedTotal, sym) : '--'}
              </span>
            </div>
            <div className="d-flex flex-wrap gap-2">
              <button
                type="button"
                id="open-rec-modal-btn"
                className="btn btn-primary btn-compact"
                onClick={openAdd}
              >
                + New Recurring Expense
              </button>
            </div>
          </div>

          {/* Overdue Payments */}
          {overdue.length > 0 && (
            <div id="overdue-section" className="mb-4">
              <h3 className="section-title text-danger">Overdue Payments</h3>
              <div id="overdue-list" className="row g-3">
                {overdue.map((item) => (
                  <MiniCard
                    key={item.id}
                    item={item}
                    sym={sym}
                    isOverdue
                    onMarkCleared={handleMarkCleared}
                  />
                ))}
              </div>
            </div>
          )}

          {/* Upcoming Payments */}
          <div className="mb-4">
            <h3 className="section-title">Upcoming Payments</h3>
            <div id="upcoming-list" className="row g-3">
              {upcoming.length > 0 ? (
                upcoming.map((item) => (
                  <MiniCard
                    key={item.id}
                    item={item}
                    sym={sym}
                    isOverdue={false}
                    onMarkCleared={handleMarkCleared}
                  />
                ))
              ) : (
                <div className="col-12">
                  <div className="empty-state py-3">
                    <p>No upcoming recurring payments.</p>
                  </div>
                </div>
              )}
            </div>
          </div>

          {/* All Recurring Rules Table */}
          <div>
            <h3 className="section-title">All Recurring Schedules</h3>
            <div
              tabIndex={0}
              role="region"
              aria-labelledby="rec-table-caption"
              className="table-wrapper"
            >
              <table className="table spendee-table">
                <caption id="rec-table-caption" className="visually-hidden">
                  All recurring expense rules
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Description</th>
                    <th scope="col">Category</th>
                    <th scope="col">Frequency</th>
                    <th scope="col">Next Payment</th>
                    <th scope="col">Status</th>
                    <th scope="col" className="text-end">
                      Amount
                    </th>
                    <th scope="col" className="text-end">
                      Actions
                    </th>
                  </tr>
                </thead>
                <tbody id="rec-tbody">
                  {allItems.length === 0 ? (
                    <tr>
                      <td colSpan={7}>
                        <div className="empty-state py-4">
                          <p>No recurring schedules yet.</p>
                        </div>
                      </td>
                    </tr>
                  ) : (
                    allItems.map((r) => (
                      <tr key={r.id}>
                        <td>
                          <strong>{r.description}</strong>
                        </td>
                        <td>{r.categoryName}</td>
                        <td>{r.frequency}</td>
                        <td>{r.nextPaymentDate}</td>
                        <td>
                          {!r.active ? (
                            <span className="badge bg-secondary">Paused</span>
                          ) : r.overdue ? (
                            <span className="badge bg-danger">Overdue</span>
                          ) : r.dueToday ? (
                            <span className="badge bg-warning text-dark">
                              Due Today
                            </span>
                          ) : r.clearedThisMonth ? (
                            <span className="badge bg-success">
                              Cleared
                            </span>
                          ) : (
                            <span className="badge badge-soft-primary">
                              Pending
                            </span>
                          )}
                        </td>
                        <td className="text-end fw-bold">
                          {formatMoney(r.amount, sym)}
                        </td>
                        <td className="text-end text-nowrap">
                          {r.active && !r.clearedThisMonth && (
                            <button
                              type="button"
                              className="btn btn-sm btn-success me-1"
                              onClick={() => handleMarkCleared(r)}
                            >
                              Mark Cleared
                            </button>
                          )}
                          {r.active && r.clearedThisMonth && (
                            <span className="small text-success me-2">
                              Next: {r.nextClearAvailableDate}
                            </span>
                          )}
                          <button
                            type="button"
                            className="btn btn-sm btn-outline-secondary me-1"
                            onClick={() => handleToggle(r.id)}
                          >
                            {r.active ? 'Pause' : 'Resume'}
                          </button>
                          <button
                            type="button"
                            className="btn btn-sm btn-outline-primary me-1"
                            onClick={() => openEdit(r)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="btn btn-sm btn-outline-danger"
                            onClick={() => handleDelete(r.id)}
                          >
                            &times;
                          </button>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>

      {/* Add / Edit Recurring Modal */}
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        id="recModal"
        title={form.id ? 'Edit Recurring Expense' : 'Add Recurring Expense'}
      >
        <form id="rec-form" onSubmit={handleSubmit}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="rec-desc" className="form-label fw-bold">
                Description
              </label>
              <input
                type="text"
                id="rec-desc"
                className="form-control"
                maxLength={150}
                required
                placeholder="e.g. Internet Bill, House Rent"
                value={form.description}
                onChange={(e) =>
                  setForm((p) => ({ ...p, description: e.target.value }))
                }
              />
            </div>
            <div className="row g-2 mb-3">
              <div className="col-6">
                <label htmlFor="rec-amount" className="form-label fw-bold">
                  Amount
                </label>
                <input
                  type="number"
                  id="rec-amount"
                  className="form-control"
                  min="0.01"
                  step="0.01"
                  required
                  value={form.amount}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, amount: e.target.value }))
                  }
                />
              </div>
              <div className="col-6">
                <label htmlFor="rec-freq" className="form-label fw-bold">
                  Frequency
                </label>
                <select
                  id="rec-freq"
                  className="form-select"
                  required
                  value={form.frequency}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, frequency: e.target.value }))
                  }
                >
                  <option value="MONTHLY">Monthly</option>
                  <option value="WEEKLY">Weekly</option>
                  <option value="DAILY">Daily</option>
                  <option value="YEARLY">Yearly</option>
                </select>
              </div>
            </div>
            <div className="row g-2 mb-3">
              <div className="col-6">
                <label htmlFor="rec-category" className="form-label fw-bold">
                  Category
                </label>
                <select
                  id="rec-category"
                  className="form-select"
                  value={form.categoryId}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, categoryId: e.target.value }))
                  }
                >
                  {categories.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="col-6">
                <label htmlFor="rec-method" className="form-label fw-bold">
                  Payment Method
                </label>
                <select
                  id="rec-method"
                  className="form-select"
                  required
                  value={form.paymentMethod}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, paymentMethod: e.target.value }))
                  }
                >
                  <option value="UPI">UPI</option>
                  <option value="BANK_TRANSFER">Bank Transfer</option>
                  <option value="CREDIT_CARD">Credit Card</option>
                  <option value="DEBIT_CARD">Debit Card</option>
                  <option value="CASH">Cash</option>
                </select>
              </div>
            </div>
            <div className="row g-2">
              <div className="col-6">
                <label htmlFor="rec-start" className="form-label fw-bold">
                  Start Date
                </label>
                <input
                  type="date"
                  id="rec-start"
                  className="form-control"
                  required
                  value={form.startDate}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, startDate: e.target.value }))
                  }
                />
              </div>
              <div className="col-6">
                <label htmlFor="rec-next" className="form-label fw-bold">
                  Next Payment Date
                </label>
                <input
                  type="date"
                  id="rec-next"
                  className="form-control"
                  required
                  value={form.nextPaymentDate}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, nextPaymentDate: e.target.value }))
                  }
                />
              </div>
            </div>
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setModalOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary btn-compact">
              Save Schedule
            </button>
          </div>
        </form>
      </Modal>
    </>
  );
}
