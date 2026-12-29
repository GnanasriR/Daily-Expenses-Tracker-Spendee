import { useCallback, useEffect, useState } from 'react';
import Navbar from '../components/Navbar';
import ToastRegion from '../components/ToastRegion';
import Modal from '../components/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiFetch, formatMoney, todayIso } from '../lib/api';

export default function GoalsPage() {
  const { currencySymbol: sym } = useAuth();
  const { showToast } = useToast();

  const [goals, setGoals] = useState([]);
  const [loading, setLoading] = useState(true);

  const [goalModalOpen, setGoalModalOpen] = useState(false);
  const [goalForm, setGoalForm] = useState({
    id: '',
    title: '',
    targetAmount: '',
    targetDate: '',
  });

  const [contribModalOpen, setContribModalOpen] = useState(false);
  const [contribTarget, setContribTarget] = useState(null);
  const [contribForm, setContribForm] = useState({
    amount: '',
    contributionDate: todayIso(),
    note: '',
  });

  useEffect(() => {
    document.title = 'Savings Goals — FinBuddy';
  }, []);

  const loadGoals = useCallback(async () => {
    setLoading(true);
    try {
      const data = await apiFetch('/api/goals');
      setGoals(Array.isArray(data) ? data : []);
    } catch (err) {
      showToast(err.message, 'danger');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    loadGoals();
  }, [loadGoals]);

  const totalSaved = goals.reduce((acc, g) => acc + Number(g.savedAmount || 0), 0);

  const openCreateGoal = () => {
    setGoalForm({ id: '', title: '', targetAmount: '', targetDate: '' });
    setGoalModalOpen(true);
  };

  const openEditGoal = (g) => {
    setGoalForm({
      id: String(g.id),
      title: g.title,
      targetAmount: String(g.targetAmount),
      targetDate: g.targetDate,
    });
    setGoalModalOpen(true);
  };

  const openContrib = (g) => {
    setContribTarget(g);
    setContribForm({ amount: '', contributionDate: todayIso(), note: '' });
    setContribModalOpen(true);
  };

  const handleGoalSubmit = async (e) => {
    e.preventDefault();
    const body = {
      title: goalForm.title.trim(),
      targetAmount: Number(goalForm.targetAmount),
      targetDate: goalForm.targetDate,
    };
    try {
      if (goalForm.id) {
        await apiFetch(`/api/goals/${goalForm.id}`, {
          method: 'PUT',
          body: JSON.stringify(body),
        });
        showToast('Savings goal updated!', 'success');
      } else {
        await apiFetch('/api/goals', {
          method: 'POST',
          body: JSON.stringify(body),
        });
        showToast('Savings goal created!', 'success');
      }
      setGoalModalOpen(false);
      await loadGoals();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleDeleteGoal = async (id) => {
    if (!window.confirm('Delete this savings goal?')) return;
    try {
      await apiFetch(`/api/goals/${id}`, { method: 'DELETE' });
      showToast('Savings goal deleted.', 'success');
      await loadGoals();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleContribSubmit = async (e) => {
    e.preventDefault();
    if (!contribTarget) return;
    const body = {
      amount: Number(contribForm.amount),
      contributionDate: contribForm.contributionDate,
      note: contribForm.note.trim(),
    };
    try {
      await apiFetch(`/api/goals/${contribTarget.id}/contributions`, {
        method: 'POST',
        body: JSON.stringify(body),
      });
      setContribModalOpen(false);
      showToast('Contribution added and deducted from monthly income!', 'success');
      await loadGoals();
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
            <h2>Savings Goals</h2>
            <span className="date-badge">Track targets &amp; contributions</span>
          </header>

          <div className="d-flex justify-content-between align-items-center mb-4">
            <span
              className="small text-muted fw-semibold"
              id="goals-summary-text"
            >
              {loading
                ? 'Loading goals...'
                : `${goals.length} goal(s) · Total saved: ${formatMoney(
                    totalSaved,
                    sym
                  )}`}
            </span>
            <button
              type="button"
              id="open-goal-modal-btn"
              className="btn btn-primary btn-compact"
              onClick={openCreateGoal}
            >
              + New Savings Goal
            </button>
          </div>

          <div id="goals-grid" className="row g-3">
            {!loading && goals.length === 0 && (
              <div className="col-12">
                <div className="empty-state py-5">
                  <div className="empty-state__icon" aria-hidden="true">
                    &#127919;
                  </div>
                  <p>
                    No savings goals yet. Create your first goal to start
                    tracking!
                  </p>
                </div>
              </div>
            )}

            {goals.map((g) => {
              const done = g.status === 'COMPLETED';
              const recentContribs = (g.contributions || []).slice(0, 3);
              return (
                <div key={g.id} className="col-12 col-md-6">
                  <div className="section-card h-100 d-flex flex-column justify-content-between">
                    <div>
                      <div className="d-flex justify-content-between align-items-start mb-2">
                        <div>
                          <h3 className="section-title mb-0">{g.title}</h3>
                          <div className="small text-muted">
                            Target Date: {g.targetDate}
                          </div>
                        </div>
                        <span
                          className={`badge ${
                            done ? 'bg-success' : 'badge-soft-primary'
                          }`}
                        >
                          {done ? 'Completed' : 'Active'}
                        </span>
                      </div>

                      <div className="d-flex justify-content-between small mb-1 mt-3">
                        <span>
                          Saved: <strong>{formatMoney(g.savedAmount, sym)}</strong>
                        </span>
                        <span>
                          Target:{' '}
                          <strong>{formatMoney(g.targetAmount, sym)}</strong>
                        </span>
                      </div>
                      <div
                        className="progress mb-2"
                        role="progressbar"
                        aria-valuenow={g.completionPct}
                        aria-valuemin={0}
                        aria-valuemax={100}
                      >
                        <div
                          className="progress-bar bg-success"
                          style={{ width: `${g.completionPct}%` }}
                        />
                      </div>
                      <div className="d-flex justify-content-between small mb-3">
                        <span className="text-muted">
                          Remaining:{' '}
                          <strong>{formatMoney(g.remainingAmount, sym)}</strong>
                        </span>
                        <span
                          className="fw-bold"
                          style={{ color: 'var(--color-primary)' }}
                        >
                          {Number(g.completionPct).toFixed(1)}%
                        </span>
                      </div>

                      {recentContribs.length > 0 && (
                        <div className="border-top pt-2 mb-3">
                          <div
                            className="small fw-bold mb-1"
                            style={{ color: 'var(--color-navy)' }}
                          >
                            Recent Contributions
                          </div>
                          <ul className="list-unstyled mb-0">
                            {recentContribs.map((c, idx) => (
                              <li
                                key={c.id ?? idx}
                                className="d-flex justify-content-between small text-muted"
                              >
                                <span>
                                  {c.contributionDate}
                                  {c.note ? ` · ${c.note}` : ''}
                                </span>
                                <span className="fw-semibold">
                                  +{formatMoney(c.amount, sym)}
                                </span>
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                    </div>

                    <div className="d-flex flex-wrap gap-2 pt-2 border-top">
                      <button
                        type="button"
                        className="btn btn-primary btn-sm flex-grow-1"
                        onClick={() => openContrib(g)}
                      >
                        + Contribute
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline-primary btn-sm"
                        onClick={() => openEditGoal(g)}
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline-danger btn-sm"
                        onClick={() => handleDeleteGoal(g.id)}
                      >
                        &times;
                      </button>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>

      {/* Create / Edit Goal Modal */}
      <Modal
        open={goalModalOpen}
        onClose={() => setGoalModalOpen(false)}
        id="goalModal"
        title={goalForm.id ? 'Edit Savings Goal' : 'Create Savings Goal'}
      >
        <form id="goal-form" onSubmit={handleGoalSubmit}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="goal-title" className="form-label fw-bold">
                Goal Title
              </label>
              <input
                type="text"
                id="goal-title"
                className="form-control"
                maxLength={120}
                required
                placeholder="e.g. Buy a Laptop"
                value={goalForm.title}
                onChange={(e) =>
                  setGoalForm((p) => ({ ...p, title: e.target.value }))
                }
              />
            </div>
            <div className="mb-3">
              <label htmlFor="goal-target" className="form-label fw-bold">
                Target Amount
              </label>
              <input
                type="number"
                id="goal-target"
                className="form-control"
                min="0.01"
                step="0.01"
                required
                placeholder="50000"
                value={goalForm.targetAmount}
                onChange={(e) =>
                  setGoalForm((p) => ({ ...p, targetAmount: e.target.value }))
                }
              />
            </div>
            <div>
              <label htmlFor="goal-date" className="form-label fw-bold">
                Target Completion Date
              </label>
              <input
                type="date"
                id="goal-date"
                className="form-control"
                required
                value={goalForm.targetDate}
                onChange={(e) =>
                  setGoalForm((p) => ({ ...p, targetDate: e.target.value }))
                }
              />
            </div>
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setGoalModalOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary btn-compact">
              Save Goal
            </button>
          </div>
        </form>
      </Modal>

      {/* Add Contribution Modal */}
      <Modal
        open={contribModalOpen}
        onClose={() => setContribModalOpen(false)}
        id="contribModal"
        title="Add Contribution"
      >
        <form id="contrib-form" onSubmit={handleContribSubmit}>
          <div className="modal-body">
            <p className="small text-muted mb-3">
              Goal: <strong id="contrib-goal-title">{contribTarget?.title}</strong>
            </p>
            <div className="mb-3">
              <label htmlFor="contrib-amount" className="form-label fw-bold">
                Contribution Amount
              </label>
              <input
                type="number"
                id="contrib-amount"
                className="form-control"
                min="0.01"
                step="0.01"
                required
                value={contribForm.amount}
                onChange={(e) =>
                  setContribForm((p) => ({ ...p, amount: e.target.value }))
                }
              />
            </div>
            <div className="mb-3">
              <label htmlFor="contrib-date" className="form-label fw-bold">
                Date
              </label>
              <input
                type="date"
                id="contrib-date"
                className="form-control"
                required
                value={contribForm.contributionDate}
                onChange={(e) =>
                  setContribForm((p) => ({
                    ...p,
                    contributionDate: e.target.value,
                  }))
                }
              />
            </div>
            <div>
              <label htmlFor="contrib-note" className="form-label fw-bold">
                Note (Optional)
              </label>
              <input
                type="text"
                id="contrib-note"
                className="form-control"
                maxLength={200}
                placeholder="e.g. Monthly savings transfer"
                value={contribForm.note}
                onChange={(e) =>
                  setContribForm((p) => ({ ...p, note: e.target.value }))
                }
              />
            </div>
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setContribModalOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary btn-compact">
              Add Contribution
            </button>
          </div>
        </form>
      </Modal>
    </>
  );
}
