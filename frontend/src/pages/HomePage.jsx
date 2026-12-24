import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import AOS from 'aos';
import Navbar from '../components/Navbar';
import FlashAlert from '../components/FlashAlert';
import Modal from '../components/Modal';
import { useAuth } from '../context/AuthContext';
import {
  PAYMENT_METHODS,
  apiFetch,
  formatDecimal,
  formatLongDate,
  todayIso,
} from '../lib/api';

const LOCAL_STORAGE_KEY = 'expenses';

export default function HomePage() {
  const { user, isAuthenticated, currencySymbol, flash, setFlash, clearFlash } = useAuth();
  const [expenses, setExpenses] = useState([]);
  const [categories, setCategories] = useState([]);
  const [dailyLimit, setDailyLimit] = useState(null);
  const [totalAmount, setTotalAmount] = useState(0);
  const [totalToday, setTotalToday] = useState(0);
  const savingsGoal = user?.savingsGoal || null;

  const [name, setName] = useState('');
  const [amount, setAmount] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('CASH');
  const [submitting, setSubmitting] = useState(false);

  const [reminderOpen, setReminderOpen] = useState(false);
  const todayLabel = formatLongDate();

  useEffect(() => {
    document.title = 'Daily Expenses Tracker';
    AOS.init({ duration: 600, once: true, offset: 40 });
  }, []);

  const loadLocalDemo = useCallback(() => {
    try {
      const saved = JSON.parse(localStorage.getItem(LOCAL_STORAGE_KEY) || '[]');
      const list = Array.isArray(saved) ? saved : [];
      setExpenses(list);
      const sum = list.reduce((acc, item) => acc + Number(item.amount || 0), 0);
      setTotalAmount(sum);
      setTotalToday(sum);
    } catch {
      setExpenses([]);
      setTotalAmount(0);
      setTotalToday(0);
    }
  }, []);

  const loadAuthenticatedData = useCallback(async () => {
    const today = todayIso();
    try {
      const [cats, dl, todayTxPage, allTxPage] = await Promise.all([
        apiFetch('/api/categories?type=EXPENSE').catch(() => []),
        apiFetch('/api/budgets/daily-limit').catch(() => null),
        apiFetch(`/api/transactions?type=EXPENSE&startDate=${today}&endDate=${today}&size=100`).catch(
          () => null
        ),
        apiFetch('/api/transactions?type=EXPENSE&size=1').catch(() => null),
      ]);
      setCategories(Array.isArray(cats) ? cats : []);
      setDailyLimit(dl);
      if (todayTxPage && Array.isArray(todayTxPage.content)) {
        const mapped = todayTxPage.content.map((tx) => ({
          id: tx.id,
          name: tx.description,
          amount: Number(tx.amount || 0),
        }));
        setExpenses(mapped);
        setTotalToday(Number(todayTxPage.filteredExpenseTotal || 0));
      } else {
        setExpenses([]);
        setTotalToday(0);
      }
      if (allTxPage) {
        setTotalAmount(Number(allTxPage.filteredExpenseTotal || 0));
      }
    } catch {
      setExpenses([]);
    }
  }, []);

  useEffect(() => {
    if (isAuthenticated) {
      loadAuthenticatedData();
    } else {
      setCategories([]);
      setDailyLimit(null);
      loadLocalDemo();
    }
  }, [isAuthenticated, loadAuthenticatedData, loadLocalDemo]);

  // End-of-month goal reminder modal (matches index.html inline script)
  useEffect(() => {
    if (!isAuthenticated) return;
    try {
      const now = new Date();
      const daysInMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate();
      const isLastThreeDays = now.getDate() >= daysInMonth - 2;
      if (!isLastThreeDays) return;

      const key = `goal-reminder-${now.getFullYear()}-${now.getMonth() + 1}`;
      if (localStorage.getItem(key)) return;

      setReminderOpen(true);
      localStorage.setItem(key, 'shown');
    } catch {
      // ignore storage errors
    }
  }, [isAuthenticated]);

  const handleAddExpense = async (e) => {
    e.preventDefault();
    const trimmedName = name.trim();
    const parsedAmount = parseFloat(amount);
    if (!trimmedName || !Number.isFinite(parsedAmount) || parsedAmount <= 0) return;

    if (!isAuthenticated) {
      const next = [...expenses, { id: Date.now(), name: trimmedName, amount: parsedAmount }];
      setExpenses(next);
      localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(next));
      const sum = next.reduce((acc, item) => acc + Number(item.amount || 0), 0);
      setTotalAmount(sum);
      setTotalToday(sum);
      setName('');
      setAmount('');
      return;
    }

    setSubmitting(true);
    try {
      await apiFetch('/api/transactions', {
        method: 'POST',
        body: JSON.stringify({
          type: 'EXPENSE',
          description: trimmedName,
          amount: parsedAmount,
          categoryId: categoryId ? Number(categoryId) : null,
          paymentMethod,
          transactionDate: todayIso(),
        }),
      });
      setName('');
      setAmount('');
      setFlash({ message: 'Expense added successfully!', category: 'success' });
      await loadAuthenticatedData();
    } catch (err) {
      setFlash({ message: err.message, category: 'danger' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeleteExpense = async (expense, index) => {
    if (!isAuthenticated) {
      const next = expenses.filter((_, i) => i !== index);
      setExpenses(next);
      localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(next));
      const sum = next.reduce((acc, item) => acc + Number(item.amount || 0), 0);
      setTotalAmount(sum);
      setTotalToday(sum);
      return;
    }

    try {
      await apiFetch(`/api/transactions/${expense.id}`, { method: 'DELETE' });
      setFlash({ message: 'Expense deleted.', category: 'info' });
      await loadAuthenticatedData();
    } catch (err) {
      setFlash({ message: err.message, category: 'danger' });
    }
  };

  return (
    <>
      <Navbar />

      <div className="page-wrap">
        <div className="main-card fade-in hover-lift" role="main" data-aos="fade-up">
          <FlashAlert
            message={flash?.message}
            category={flash?.category}
            onClose={clearFlash}
          />

          <header className="page-header">
            <h2>Daily Expenses</h2>
            <span className="date-badge" id="current-date">
              {todayLabel}
            </span>
          </header>

          <div className="row g-4 align-items-start">
            <div className="col-12 col-lg-5">
              <div className="stat-card" aria-label="Today's total spending">
            <div>
              <p className="stat-card__label">Today&apos;s spendings</p>
              <p className="stat-card__value">
                <span>{currencySymbol}</span>{' '}
                <span id="total-today">{formatDecimal(totalToday)}</span>
              </p>
            </div>
            <span className="stat-card__icon" aria-hidden="true">
              &#128176;
            </span>
          </div>

          {/* Daily Spending Limit summary when authenticated */}
          {isAuthenticated && dailyLimit && (
            <div className="section-card mb-3 py-2 px-3">
              {dailyLimit.hasMonthlyBudget ? (
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
                  <div>
                    <span
                      className="small fw-bold text-uppercase"
                      style={{
                        color: 'var(--color-text-muted)',
                        letterSpacing: '0.04em',
                      }}
                    >
                      Daily Spending Limit
                    </span>
                    <div className="fw-bold" style={{ color: 'var(--color-navy)' }}>
                      <span>{dailyLimit.currencySymbol || currencySymbol}</span>
                      <span>{formatDecimal(dailyLimit.recommendedDailyLimit)}</span>{' '}
                      <span className="small fw-normal text-muted">
                        ({dailyLimit.remainingDays} day(s) left)
                      </span>
                    </div>
                  </div>
                  {dailyLimit.limitExceeded ? (
                    <span className="badge bg-danger">Daily limit exceeded</span>
                  ) : (
                    <span className="badge bg-success">Within daily limit</span>
                  )}
                </div>
              ) : (
                <div className="d-flex justify-content-between align-items-center gap-2">
                  <span className="small text-muted">
                    Set a monthly budget to see your recommended daily limit.
                  </span>
                  <Link
                    to="/budgets"
                    className="small fw-bold text-decoration-none"
                    style={{ color: 'var(--color-primary)' }}
                  >
                    Set budget &rarr;
                  </Link>
                </div>
              )}
            </div>
          )}

          <form
            id="expense-form"
            onSubmit={handleAddExpense}
            aria-label="Add expense form"
          >
            <div className="row g-2 align-items-stretch">
              <div className="col-12 col-md-6">
                <label htmlFor="expense-name" className="visually-hidden">
                  Expense description
                </label>
                <input
                  type="text"
                  id="expense-name"
                  name="expense-name"
                  className="form-control"
                  placeholder="What did you spend on?"
                  maxLength={100}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  required
                />
              </div>
              <div className="col-12 col-md-3">
                <label htmlFor="expense-amount" className="visually-hidden">
                  Amount
                </label>
                <input
                  type="number"
                  id="expense-amount"
                  name="expense-amount"
                  className="form-control"
                  placeholder="Amount"
                  min="0.01"
                  step="0.01"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  required
                />
              </div>
              <div className="col-12 col-md-3 d-grid">
                <button
                  type="submit"
                  className="btn btn-primary"
                  disabled={submitting}
                >
                  Add expense
                </button>
              </div>
            </div>

            {isAuthenticated && categories.length > 0 && (
              <div className="row g-2 mt-1">
                <div className="col-6">
                  <label htmlFor="category-id" className="visually-hidden">
                    Category
                  </label>
                  <select
                    id="category-id"
                    name="category-id"
                    className="form-select form-select-sm"
                    value={categoryId}
                    onChange={(e) => setCategoryId(e.target.value)}
                  >
                    <option value="">Category (Default: Other)</option>
                    {categories.map((cat) => (
                      <option key={cat.id} value={cat.id}>
                        {cat.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="col-6">
                  <label htmlFor="payment-method" className="visually-hidden">
                    Payment method
                  </label>
                  <select
                    id="payment-method"
                    name="payment-method"
                    className="form-select form-select-sm"
                    value={paymentMethod}
                    onChange={(e) => setPaymentMethod(e.target.value)}
                  >
                    {PAYMENT_METHODS.map((pm) => (
                      <option key={pm.value} value={pm.value}>
                        {pm.label}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
            )}
              </form>

              <div className="d-flex gap-2 flex-wrap mt-3">
                <Link to="/dashboard" className="btn btn-secondary btn-sm">
                  View Dashboard
                </Link>
                {isAuthenticated && (
                  <Link to="/transactions" className="btn btn-secondary btn-sm">
                    All Transactions
                  </Link>
                )}
              </div>
            </div>

            <div className="col-12 col-lg-7">
              <div
                className="expense-list mt-0"
                id="expense-list"
                aria-live="polite"
                aria-label="List of expenses"
              >
            {expenses.length > 0 ? (
              <ul className="list-group list-group-flush">
                {expenses.map((expense, index) => (
                  <li
                    key={expense.id ?? index}
                    className="list-group-item fade-in"
                    data-aos="fade-right"
                    data-aos-delay={index * 40}
                  >
                    <div className="row align-items-center g-2">
                      <div className="col-6">
                        <span className="expense-name">{expense.name}</span>
                      </div>
                      <div className="col-3 text-end">
                        <span className="expense-amount">
                          <span>{currencySymbol}</span>
                          <span>{formatDecimal(expense.amount)}</span>
                        </span>
                      </div>
                      <div className="col-3 text-end">
                        <button
                          type="button"
                          className="btn btn-outline-danger btn-sm hover-lift"
                          aria-label={`Delete ${expense.name}`}
                          onClick={() => handleDeleteExpense(expense, index)}
                        >
                          &times;
                        </button>
                      </div>
                    </div>
                  </li>
                ))}
              </ul>
            ) : (
              <div className="empty-state">
                <div className="empty-state__icon" aria-hidden="true">
                  &#128221;
                </div>
                <p>No expenses yet today. Add your first one above!</p>
              </div>
            )}
          </div>

              <div className="total-footer d-flex flex-wrap justify-content-between align-items-center gap-2">
                {isAuthenticated && (
                  <Link
                    to="/transactions"
                    className="small fw-bold text-decoration-none"
                    style={{ color: 'var(--color-primary)' }}
                  >
                    Full transaction history &rarr;
                  </Link>
                )}
                <span>
                  All-time total: <span>{currencySymbol}</span>{' '}
                  <span id="total-amount">{formatDecimal(totalAmount)}</span>
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {isAuthenticated && (
        <Modal
          open={reminderOpen}
          onClose={() => setReminderOpen(false)}
          id="goalReminderModal"
          title="Keep Going!"
          footer={
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setReminderOpen(false)}
            >
              Got it
            </button>
          }
        >
          <div className="modal-body">
            {savingsGoal != null ? (
              <p className="mb-2">
                Your savings goal:{' '}
                <strong>
                  <span>{currencySymbol}</span> <span>{savingsGoal}</span>
                </strong>
              </p>
            ) : (
              <p className="mb-2">
                Set a savings goal in Settings to track your progress!
              </p>
            )}
            <p className="mb-0 text-muted">
              Small steps today, big leaps tomorrow. Your future self will thank
              you!
            </p>
          </div>
        </Modal>
      )}
    </>
  );
}
