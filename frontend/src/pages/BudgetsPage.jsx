import { useCallback, useEffect, useState } from 'react';
import Navbar from '../components/Navbar';
import ToastRegion from '../components/ToastRegion';
import Modal from '../components/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiFetch, currentMonthStr, formatMoney } from '../lib/api';

function BudgetCard({ b, sym, onEdit, onDelete }) {
  const barColor = b.exceeded
    ? 'bg-danger'
    : Number(b.utilizationPct) >= 80
    ? 'bg-warning'
    : 'bg-success';
  const width = Math.min(100, Number(b.utilizationPct || 0));

  return (
    <div className={`budget-card ${b.exceeded ? 'is-exceeded' : ''} h-100`}>
      <div className="d-flex justify-content-between align-items-start mb-2">
        <div>
          <div className="fw-bold" style={{ color: 'var(--color-navy)' }}>
            {b.categoryName}
          </div>
          <div className="small text-muted">
            {formatMoney(b.spentAmount, sym)} spent of{' '}
            {formatMoney(b.budgetAmount, sym)}
          </div>
        </div>
        <div className="d-flex align-items-center gap-1">
          {b.alertLevel === 'EXCEEDED' ? (
            <span className="badge bg-danger">EXCEEDED</span>
          ) : b.alertLevel === 'OK' ? (
            <span className="badge bg-success">On Track</span>
          ) : (
            <span className="badge bg-warning text-dark">
              Alert {b.alertLevel}
            </span>
          )}
        </div>
      </div>
      <div
        className="progress mb-2"
        role="progressbar"
        aria-valuenow={b.utilizationPct}
        aria-valuemin={0}
        aria-valuemax={100}
      >
        <div className={`progress-bar ${barColor}`} style={{ width: `${width}%` }} />
      </div>
      <div className="d-flex justify-content-between align-items-center small">
        <span
          className={`fw-bold ${Number(b.remainingAmount) < 0 ? 'text-danger' : ''}`}
        >
          Remaining: {formatMoney(b.remainingAmount, sym)} (
          {Number(b.utilizationPct).toFixed(1)}%)
        </span>
        <div className="d-flex gap-1">
          <button
            type="button"
            className="btn btn-sm btn-outline-primary"
            onClick={() => onEdit(b)}
          >
            Edit
          </button>
          <button
            type="button"
            className="btn btn-sm btn-outline-danger"
            onClick={() => onDelete(b.id)}
          >
            &times;
          </button>
        </div>
      </div>
    </div>
  );
}

export default function BudgetsPage() {
  const { currencySymbol: defaultSymbol } = useAuth();
  const { showToast } = useToast();

  const [month, setMonth] = useState(currentMonthStr());
  const [categories, setCategories] = useState([]);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);

  const [modalOpen, setModalOpen] = useState(false);
  const [bScope, setBScope] = useState('');
  const [bMonth, setBMonth] = useState(currentMonthStr());
  const [bAmount, setBAmount] = useState('');

  useEffect(() => {
    document.title = 'Smart Budgets & Daily Limit — Spendee';
  }, []);

  const loadCategories = useCallback(async () => {
    try {
      const cats = await apiFetch('/api/categories?type=EXPENSE');
      setCategories(Array.isArray(cats) ? cats : []);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  }, [showToast]);

  const loadBudgets = useCallback(
    async (targetMonth) => {
      setLoading(true);
      try {
        const res = await apiFetch(
          `/api/budgets?month=${encodeURIComponent(targetMonth)}`
        );
        setData(res);
      } catch (err) {
        showToast(err.message, 'danger');
      } finally {
        setLoading(false);
      }
    },
    [showToast]
  );

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  useEffect(() => {
    loadBudgets(month);
  }, [month, loadBudgets]);

  const openSetModal = () => {
    setBScope('');
    setBMonth(month);
    setBAmount('');
    setModalOpen(true);
  };

  const openEditModal = (b) => {
    setBScope(b.categoryId ? String(b.categoryId) : '');
    setBMonth(month);
    setBAmount(String(b.budgetAmount || ''));
    setModalOpen(true);
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this budget?')) return;
    try {
      await apiFetch(`/api/budgets/${id}`, { method: 'DELETE' });
      showToast('Budget deleted.', 'success');
      await loadBudgets(month);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const body = {
      categoryId: bScope ? Number(bScope) : null,
      budgetMonth: bMonth,
      amount: Number(bAmount),
    };
    try {
      await apiFetch('/api/budgets', {
        method: 'POST',
        body: JSON.stringify(body),
      });
      setModalOpen(false);
      showToast('Budget saved successfully!', 'success');
      if (body.budgetMonth !== month) {
        setMonth(body.budgetMonth);
      } else {
        await loadBudgets(month);
      }
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const sym = data?.currencySymbol || defaultSymbol;
  const dl = data?.dailyLimit;

  return (
    <>
      <Navbar />

      <div className="page-wrap page-wrap--wide">
        <div className="main-card fade-in" role="main">
          <ToastRegion />

          <header className="page-header">
            <h2>Smart Budget &amp; Daily Limit</h2>
            <span className="date-badge">
              Automated alerts at 80%, 90% &amp; 100%
            </span>
          </header>

          {/* Month Picker & Overall Budget Quick Action */}
          <div className="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
            <div>
              <label
                htmlFor="budget-month"
                className="form-label small fw-bold mb-1"
              >
                Budget Month
              </label>
              <input
                type="month"
                id="budget-month"
                className="form-control"
                value={month}
                onChange={(e) => setMonth(e.target.value)}
              />
            </div>
            <button
              type="button"
              id="set-overall-btn"
              className="btn btn-primary btn-compact"
              onClick={openSetModal}
            >
              + Set / Update Budget
            </button>
          </div>

          {/* Daily Spending Limit & Overall Monthly Budget */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <div
                className="stat-card h-100 mb-0"
                id="daily-limit-card"
                aria-label="Dynamic daily spending limit"
              >
                <div>
                  <p className="stat-card__label">Recommended Daily Spending Limit</p>
                  <p className="stat-card__value" id="daily-limit-value">
                    {!dl
                      ? '--'
                      : dl.hasMonthlyBudget
                      ? formatMoney(dl.recommendedDailyLimit, sym)
                      : 'Not Set'}
                  </p>
                  <p className="small mb-0 mt-1 opacity-75" id="daily-limit-sub">
                    {!dl
                      ? 'Loading...'
                      : dl.hasMonthlyBudget
                      ? `${dl.statusMessage} (Remaining: ${formatMoney(
                          dl.remainingBudget,
                          sym
                        )} / ${dl.remainingDays} day(s))`
                      : dl.statusMessage}
                  </p>
                </div>
                <div className="text-end">
                  <div className="small text-uppercase fw-bold opacity-75">
                    Today Spent
                  </div>
                  <div className="fs-5 fw-bold" id="daily-today-spent">
                    {dl ? formatMoney(dl.todaySpent, sym) : '--'}
                  </div>
                </div>
              </div>
            </div>

            <div className="col-12 col-lg-6">
              <div className="section-card h-100">
                <div className="d-flex justify-content-between align-items-center mb-2">
                  <h3 className="section-title mb-0">Overall Monthly Budget</h3>
                  <span className="small text-muted" id="overall-summary-text">
                    {data
                      ? `Total spent in ${data.month}: ${formatMoney(
                          data.totalSpentThisMonth,
                          sym
                        )}`
                      : ''}
                  </span>
                </div>
                <div id="overall-budget-body">
                  {loading ? (
                    'Loading...'
                  ) : data?.overallBudget ? (
                    <BudgetCard
                      b={data.overallBudget}
                      sym={sym}
                      onEdit={openEditModal}
                      onDelete={handleDelete}
                    />
                  ) : (
                    <div className="empty-state py-3">
                      <p>
                        No overall monthly budget set for {data?.month || month}.
                      </p>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>

          {/* Active Budget Alerts */}
          {data?.alerts?.length > 0 && (
            <div id="budget-alerts-box" className="mb-4">
              <div className="alert alert-warning mb-0">
                <strong>Budget Alerts:</strong> {data.alerts.join(' | ')}
              </div>
            </div>
          )}

          {/* Exceeded Budgets Highlight */}
          {data?.exceededBudgets?.length > 0 && (
            <div id="exceeded-section" className="mb-4">
              <h3 className="section-title text-danger">Exceeded Budgets</h3>
              <div id="exceeded-list" className="row g-3">
                {data.exceededBudgets.map((b) => (
                  <div key={b.id} className="col-12 col-md-6 col-xl-4">
                    <BudgetCard
                      b={b}
                      sym={sym}
                      onEdit={openEditModal}
                      onDelete={handleDelete}
                    />
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Category Budgets */}
          <div>
            <h3 className="section-title">Category Budgets</h3>
            <div id="category-budgets-list" className="row g-3">
              {data?.categoryBudgets?.length > 0 ? (
                data.categoryBudgets.map((b) => (
                  <div key={b.id} className="col-12 col-md-6 col-xl-4">
                    <BudgetCard
                      b={b}
                      sym={sym}
                      onEdit={openEditModal}
                      onDelete={handleDelete}
                    />
                  </div>
                ))
              ) : (
                <div className="col-12">
                  <div className="empty-state py-4">
                    <div className="empty-state__icon" aria-hidden="true">
                      &#128202;
                    </div>
                    <p>No category budgets created for this month yet.</p>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Set / Update Budget Modal */}
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        id="budgetModal"
        title="Set Monthly Budget"
      >
        <form id="budget-form" onSubmit={handleSubmit}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="b-scope" className="form-label fw-bold">
                Budget Scope
              </label>
              <select
                id="b-scope"
                className="form-select"
                value={bScope}
                onChange={(e) => setBScope(e.target.value)}
              >
                <option value="">Overall Monthly Budget</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="mb-3">
              <label htmlFor="b-month" className="form-label fw-bold">
                Month
              </label>
              <input
                type="month"
                id="b-month"
                className="form-control"
                required
                value={bMonth}
                onChange={(e) => setBMonth(e.target.value)}
              />
            </div>
            <div>
              <label htmlFor="b-amount" className="form-label fw-bold">
                Budget Amount
              </label>
              <input
                type="number"
                id="b-amount"
                className="form-control"
                min="0.01"
                step="0.01"
                required
                placeholder="e.g. 25000"
                value={bAmount}
                onChange={(e) => setBAmount(e.target.value)}
              />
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
              Save Budget
            </button>
          </div>
        </form>
      </Modal>
    </>
  );
}
