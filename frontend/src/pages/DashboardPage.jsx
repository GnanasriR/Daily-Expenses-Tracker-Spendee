import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import AOS from 'aos';
import Navbar from '../components/Navbar';
import ChartCanvas from '../components/ChartCanvas';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import ToastRegion from '../components/ToastRegion';
import { apiFetch, formatDecimal } from '../lib/api';

export default function DashboardPage() {
  const [vm, setVm] = useState(null);
  const [loading, setLoading] = useState(true);
  const { currencySymbol: defaultSymbol, setCurrencySymbol } = useAuth();
  const { showToast } = useToast();

  useEffect(() => {
    document.title = 'Dashboard — FinBuddy';
    AOS.init({ duration: 600, once: true, offset: 40 });
  }, []);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const data = await apiFetch('/api/dashboard');
        if (!active) return;
        setVm(data);
        if (data?.currencySymbol) setCurrencySymbol(data.currencySymbol);
      } catch (err) {
        if (active) showToast(err.message, 'danger');
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [setCurrencySymbol, showToast]);

  const sym = vm?.currencySymbol || defaultSymbol;

  const expenseChartConfig = useMemo(() => {
    if (!vm) return null;
    const labelsReady = vm.labels?.length ? vm.labels : ['No data yet'];
    const dataReady = vm.amounts?.length ? vm.amounts : [0];
    return {
      type: 'bar',
      data: {
        labels: labelsReady,
        datasets: [
          {
            label: `Expenses (${sym})`,
            data: dataReady,
            backgroundColor: 'rgba(20, 83, 116, 0.78)',
            borderColor: '#0f3d5b',
            borderWidth: 1,
            borderRadius: 8,
            borderSkipped: false,
          },
        ],
      },
      options: {
        responsive: true,
        maintainAspectRatio: true,
        aspectRatio: 1.8,
        plugins: { legend: { display: false } },
        scales: {
          x: {
            grid: { display: false },
            ticks: { font: { family: 'Plus Jakarta Sans', weight: '600' } },
          },
          y: {
            beginAtZero: true,
            grid: { color: 'rgba(163, 210, 202, 0.4)' },
            ticks: { font: { family: 'Plus Jakarta Sans' } },
          },
        },
      },
    };
  }, [vm, sym]);

  const balanceNum = Number(vm?.currentBalance || 0);
  const budget = vm?.overallBudget;
  const dailyLimit = vm?.dailyLimit;
  const budgetPct = Number(budget?.utilizationPct || 0);
  const budgetBarClass = budget?.exceeded
    ? 'bg-danger'
    : budgetPct >= 80
    ? 'bg-warning'
    : 'bg-success';
  const budgetBadgeClass = budget?.exceeded
    ? 'bg-danger'
    : budgetPct >= 80
    ? 'bg-warning text-dark'
    : 'bg-success';

  return (
    <>
      <Navbar />

      <div
        className="page-wrap page-wrap--wide dashboard-wrap"
        style={{ maxWidth: '816px' }}
      >
        <div className="main-card fade-in hover-lift" role="main" data-aos="fade-up">
          <ToastRegion />

          <header className="page-header">
            <h2>Dashboard</h2>
            <span className="date-badge">Expense breakdown</span>
          </header>

          {loading ? (
            <div className="text-center py-5 text-muted">
              <div className="spinner-border spinner-border-sm me-2" role="status" />
              Loading dashboard...
            </div>
          ) : !vm ? (
            <div className="empty-state py-5">
              <p>Unable to load dashboard data. Please sign in and try again.</p>
            </div>
          ) : (
            <>
              {/* Top KPI Strip */}
              <div className="stat-grid stat-grid--4 mt-0 mb-4">
                <div className="stat-grid__item">
                  <div className="label">Total Income</div>
                  <div className="value">
                    <span>{sym}</span>
                    <span>{formatDecimal(vm.totalIncome)}</span>
                  </div>
                </div>
                <div className="stat-grid__item">
                  <div className="label">Total Expenses</div>
                  <div className="value">
                    <span>{sym}</span>
                    <span>{formatDecimal(vm.totalExpenses)}</span>
                  </div>
                </div>
                <div className="stat-grid__item">
                  <div className="label">Current Balance</div>
                  <div
                    className="value"
                    style={{
                      color:
                        balanceNum < 0
                          ? 'var(--color-danger)'
                          : 'var(--color-success)',
                    }}
                  >
                    <span>{sym}</span>
                    <span>{formatDecimal(vm.currentBalance)}</span>
                  </div>
                </div>
                <div className="stat-grid__item">
                  <div className="label">This Month Deducted</div>
                  <div className="value">
                    <span>{sym}</span>
                    <span>{formatDecimal(vm.monthSpent)}</span>
                  </div>
                </div>
              </div>

              {/* Total Savings & Monthly Income Deduction Breakdown */}
              <div className="row g-3 mb-4">
                <div className="col-12 col-md-5">
                  <div className="stat-card h-100 mb-0 flex-column align-items-start justify-content-between">
                    <div>
                      <p className="stat-card__label">Total Savings</p>
                      <p className="stat-card__value">
                        {sym}
                        {formatDecimal(vm.totalSavings)}
                      </p>
                      <p className="small mb-0 mt-2 opacity-75">
                        Remaining income automatically rolls over here at the
                        end of each month.
                      </p>
                    </div>
                    {vm.monthlyBreakdown && (
                      <div className="small mt-3 pt-2 border-top border-light border-opacity-25 w-100">
                        <span className="opacity-75">
                          Projected rollover ({vm.monthlyBreakdown.month}):{' '}
                        </span>
                        <strong>
                          {sym}
                          {formatDecimal(vm.monthlyBreakdown.rolloverEligible)}
                        </strong>
                      </div>
                    )}
                  </div>
                </div>

                <div className="col-12 col-md-7">
                  <div className="section-card h-100">
                    <h3 className="section-title mb-2">
                      Monthly Income Breakdown
                      {vm.monthlyBreakdown ? ` (${vm.monthlyBreakdown.month})` : ''}
                    </h3>
                    {vm.monthlyBreakdown ? (
                      <div className="small">
                        <div className="d-flex justify-content-between py-1 border-bottom">
                          <span className="fw-semibold">Monthly Income</span>
                          <span className="fw-bold text-success">
                            {sym}
                            {formatDecimal(vm.monthlyBreakdown.income)}
                          </span>
                        </div>
                        <div className="d-flex justify-content-between py-1 border-bottom">
                          <span>&minus; Regular Expenses</span>
                          <span>
                            {sym}
                            {formatDecimal(vm.monthlyBreakdown.regularExpenses)}
                          </span>
                        </div>
                        <div className="d-flex justify-content-between py-1 border-bottom">
                          <span>&minus; Recurring Payments</span>
                          <span>
                            {sym}
                            {formatDecimal(vm.monthlyBreakdown.recurringExpenses)}
                          </span>
                        </div>
                        <div className="d-flex justify-content-between py-1 border-bottom">
                          <span>&minus; Savings Goal Contributions</span>
                          <span>
                            {sym}
                            {formatDecimal(vm.monthlyBreakdown.savingsContributions)}
                          </span>
                        </div>
                        <div className="d-flex justify-content-between py-1 border-bottom">
                          <span>&minus; Split Expenses (Your Share)</span>
                          <span>
                            {sym}
                            {formatDecimal(vm.monthlyBreakdown.splitExpenses)}
                          </span>
                        </div>
                        <div className="d-flex justify-content-between pt-2 fw-bold">
                          <span style={{ color: 'var(--color-navy)' }}>
                            = Remaining Income
                          </span>
                          <span
                            style={{
                              color:
                                Number(vm.monthlyBreakdown.remainingIncome) < 0
                                  ? 'var(--color-danger)'
                                  : 'var(--color-primary)',
                            }}
                          >
                            {sym}
                            {formatDecimal(vm.monthlyBreakdown.remainingIncome)}
                          </span>
                        </div>
                      </div>
                    ) : (
                      <p className="small text-muted mb-0">No breakdown available.</p>
                    )}

                    {vm.savingsHistory?.length > 0 && (
                      <div className="border-top mt-3 pt-2">
                        <div
                          className="small fw-bold mb-1"
                          style={{ color: 'var(--color-navy)' }}
                        >
                          Recent Month-End Rollovers
                        </div>
                        {vm.savingsHistory.map((h) => (
                          <div
                            key={h.id}
                            className="d-flex justify-content-between small text-muted"
                          >
                            <span>{h.closureMonth}</span>
                            <span className="fw-semibold text-success">
                              +{sym}
                              {formatDecimal(h.rolledOverAmount)}
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              </div>

              {/* Budget Utilization & Daily Spending Limit */}
              <div className="row g-3 mb-4">
                <div className="col-12 col-md-6">
                  <div className="section-card h-100">
                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <h3 className="section-title mb-0">Monthly Budget</h3>
                      <Link
                        to="/budgets"
                        className="small fw-bold text-decoration-none"
                        style={{ color: 'var(--color-primary)' }}
                      >
                        Manage &rarr;
                      </Link>
                    </div>
                    {budget ? (
                      <div>
                        <div className="d-flex justify-content-between align-items-center mb-1">
                          <span className="small text-muted">
                            Spent{' '}
                            <strong>
                              {sym}
                              {formatDecimal(budget.spentAmount)}
                            </strong>{' '}
                            of{' '}
                            <strong>
                              {sym}
                              {formatDecimal(budget.budgetAmount)}
                            </strong>
                          </span>
                          <span className={`badge ${budgetBadgeClass}`}>
                            {formatDecimal(budgetPct, 1)}%
                          </span>
                        </div>
                        <div
                          className="progress mb-2"
                          role="progressbar"
                          aria-label="Monthly budget utilization"
                          aria-valuenow={budgetPct}
                          aria-valuemin={0}
                          aria-valuemax={100}
                        >
                          <div
                            className={`progress-bar ${budgetBarClass}`}
                            style={{ width: `${Math.min(100, budgetPct)}%` }}
                          />
                        </div>
                        <div
                          className="small fw-semibold"
                          style={{
                            color:
                              Number(budget.remainingAmount) < 0
                                ? 'var(--color-danger)'
                                : 'var(--color-navy)',
                          }}
                        >
                          Remaining budget: {sym}
                          {formatDecimal(budget.remainingAmount)}
                        </div>
                      </div>
                    ) : (
                      <div className="text-muted small py-2">
                        No overall monthly budget set yet.{' '}
                        <Link
                          to="/budgets"
                          className="fw-bold"
                          style={{ color: 'var(--color-primary)' }}
                        >
                          Set one now
                        </Link>{' '}
                        to track utilization and alerts.
                      </div>
                    )}
                  </div>
                </div>

                <div className="col-12 col-md-6">
                  <div className="section-card h-100">
                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <h3 className="section-title mb-0">Daily Spending Limit</h3>
                      <span className="badge badge-soft-primary">
                        {dailyLimit?.remainingDays ?? 0} day(s) left
                      </span>
                    </div>
                    {dailyLimit?.hasMonthlyBudget ? (
                      <div>
                        <div className="d-flex justify-content-between align-items-baseline mb-1">
                          <span
                            className="fs-4 fw-bold"
                            style={{ color: 'var(--color-navy)' }}
                          >
                            {sym}
                            {formatDecimal(dailyLimit.recommendedDailyLimit)}
                          </span>
                          <span className="small text-muted">
                            Today:{' '}
                            <strong>
                              {sym}
                              {formatDecimal(dailyLimit.todaySpent)}
                            </strong>
                          </span>
                        </div>
                        {dailyLimit.limitExceeded ? (
                          <div className="alert alert-danger py-1 px-2 small mb-0 mt-2">
                            {dailyLimit.statusMessage}
                          </div>
                        ) : (
                          <div className="small text-muted mt-1">
                            {dailyLimit.statusMessage}
                          </div>
                        )}
                      </div>
                    ) : (
                      <div className="text-muted small py-2">
                        {dailyLimit?.statusMessage ||
                          'Set a monthly budget to see your daily limit.'}
                      </div>
                    )}
                  </div>
                </div>
              </div>

              {/* Charts */}
              <div className="row g-3 mb-4">
                <div className="col-12">
                  <figure className="chart-container h-100">
                    <ChartCanvas
                      id="expenseChart"
                      className="dashboard-chart"
                      ariaLabel="Category-wise expense chart"
                      config={expenseChartConfig}
                    />
                    <figcaption className="text-muted text-center">
                      Spending by category this month
                    </figcaption>
                  </figure>
                </div>
              </div>

              {/* Profile / Monthly Savings Rate */}
              {Number(vm.incomeVal) > 0 && vm.savingsPct != null && (
                <div className="mb-4">
                  <div className="stat-grid" data-aos="fade-up" data-aos-delay="100">
                    <div className="stat-grid__item">
                      <div className="label">Income</div>
                      <div className="value">
                        <span>{sym}</span> <span>{formatDecimal(vm.incomeVal)}</span>
                      </div>
                    </div>
                    <div className="stat-grid__item">
                      <div className="label">Spent</div>
                      <div className="value">
                        <span>{sym}</span> <span>{formatDecimal(vm.monthSpent)}</span>
                      </div>
                    </div>
                    <div className="stat-grid__item">
                      <div className="label">Saved</div>
                      <div className="value">
                        <span>{sym}</span>{' '}
                        <span>{formatDecimal(vm.monthlySavingsAmount)}</span>
                      </div>
                    </div>
                  </div>
                  <div className="mt-3" data-aos="fade-up" data-aos-delay="150">
                    <div className="d-flex justify-content-between mb-1">
                      <span
                        className="fw-semibold text-muted"
                        style={{ fontSize: '0.85rem' }}
                      >
                        Savings rate
                      </span>
                      <span
                        className="fw-bold"
                        style={{ color: 'var(--color-primary)' }}
                      >
                        {formatDecimal(vm.savingsPct, 1)}%
                      </span>
                    </div>
                    <div
                      className="progress"
                      role="progressbar"
                      aria-label="Savings percentage"
                      aria-valuenow={vm.savingsPct}
                      aria-valuemin={0}
                      aria-valuemax={100}
                    >
                      <div
                        className="progress-bar bg-success"
                        style={{ width: `${vm.savingsPct}%` }}
                      />
                    </div>
                  </div>
                </div>
              )}

              {/* Recent Transactions, Upcoming Recurring, Savings Goals */}
              <div className="row g-3">
                <div className="col-12 col-lg-4">
                  <div className="section-card h-100">
                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <h3 className="section-title mb-0">Recent Transactions</h3>
                      <Link
                        to="/transactions"
                        className="small fw-bold text-decoration-none"
                        style={{ color: 'var(--color-primary)' }}
                      >
                        All &rarr;
                      </Link>
                    </div>
                    {vm.recentTransactions?.length > 0 ? (
                      <ul className="list-group list-group-flush">
                        {vm.recentTransactions.map((tx) => (
                          <li
                            key={tx.id}
                            className="list-group-item px-0 bg-transparent d-flex justify-content-between align-items-center"
                          >
                            <div className="me-2 text-truncate">
                              <div
                                className="fw-bold small text-truncate"
                                style={{ color: 'var(--color-navy)' }}
                              >
                                {tx.description}
                              </div>
                              <div
                                className="text-muted"
                                style={{ fontSize: '0.75rem' }}
                              >
                                {tx.transactionDate} &middot; {tx.categoryName}
                              </div>
                            </div>
                            <span
                              className="fw-bold small text-nowrap"
                              style={{
                                color:
                                  tx.type === 'INCOME'
                                    ? 'var(--color-success)'
                                    : 'var(--color-navy)',
                              }}
                            >
                              {tx.type === 'INCOME' ? '+' : ''}
                              {sym}
                              {formatDecimal(tx.amount)}
                            </span>
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <p className="small text-muted mb-0">
                        No transactions this month yet.
                      </p>
                    )}
                  </div>
                </div>

                <div className="col-12 col-lg-4">
                  <div className="section-card h-100">
                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <h3 className="section-title mb-0">Upcoming Recurring</h3>
                      <Link
                        to="/recurring"
                        className="small fw-bold text-decoration-none"
                        style={{ color: 'var(--color-primary)' }}
                      >
                        Manage &rarr;
                      </Link>
                    </div>
                    {vm.upcomingRecurring?.length > 0 ? (
                      <ul className="list-group list-group-flush">
                        {vm.upcomingRecurring.map((rec) => (
                          <li
                            key={rec.id}
                            className="list-group-item px-0 bg-transparent d-flex justify-content-between align-items-center"
                          >
                            <div className="me-2 text-truncate">
                              <div
                                className="fw-bold small text-truncate"
                                style={{ color: 'var(--color-navy)' }}
                              >
                                {rec.description}
                              </div>
                              <div
                                className="text-muted"
                                style={{ fontSize: '0.75rem' }}
                              >
                                {rec.nextPaymentDate} &middot; {rec.frequency}
                              </div>
                            </div>
                            <span
                              className="fw-bold small text-nowrap"
                              style={{ color: 'var(--color-primary)' }}
                            >
                              {sym}
                              {formatDecimal(rec.amount)}
                            </span>
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <p className="small text-muted mb-0">
                        No upcoming recurring payments.
                      </p>
                    )}
                  </div>
                </div>

                <div className="col-12 col-lg-4">
                  <div className="section-card h-100">
                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <h3 className="section-title mb-0">Savings Goals</h3>
                      <Link
                        to="/goals"
                        className="small fw-bold text-decoration-none"
                        style={{ color: 'var(--color-primary)' }}
                      >
                        Goals &rarr;
                      </Link>
                    </div>
                    {vm.savingsGoals?.length > 0 ? (
                      <div className="d-flex flex-column gap-2">
                        {vm.savingsGoals.map((g) => (
                          <div key={g.id}>
                            <div className="d-flex justify-content-between small mb-1">
                              <span
                                className="fw-bold text-truncate me-2"
                                style={{ color: 'var(--color-navy)' }}
                              >
                                {g.title}
                              </span>
                              <span
                                className="fw-semibold"
                                style={{ color: 'var(--color-primary)' }}
                              >
                                {formatDecimal(g.completionPct, 0)}%
                              </span>
                            </div>
                            <div className="progress" style={{ height: '8px' }}>
                              <div
                                className="progress-bar bg-success"
                                style={{ width: `${g.completionPct}%` }}
                              />
                            </div>
                          </div>
                        ))}
                      </div>
                    ) : (
                      <p className="small text-muted mb-0">
                        No savings goals created yet.
                      </p>
                    )}
                  </div>
                </div>
              </div>

              <p className="motivation-banner">
                Spend less, save more — every bit counts.
              </p>
            </>
          )}
        </div>

        <div className="page-actions">
          <Link to="/index" className="btn btn-secondary">
            Back to tracker
          </Link>
        </div>
      </div>
    </>
  );
}
