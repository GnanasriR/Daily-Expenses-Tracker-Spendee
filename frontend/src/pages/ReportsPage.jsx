import { useCallback, useEffect, useState } from 'react';
import Navbar from '../components/Navbar';
import ToastRegion from '../components/ToastRegion';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiFetch, currentMonthStr, formatMoney } from '../lib/api';

export default function ReportsPage() {
  const { currencySymbol: defaultSymbol } = useAuth();
  const { showToast } = useToast();

  const [month, setMonth] = useState(currentMonthStr());
  const [report, setReport] = useState(null);

  useEffect(() => {
    document.title = 'Financial Reports — FinBuddy';
  }, []);

  const loadReport = useCallback(
    async (targetMonth) => {
      try {
        const res = await apiFetch(
          `/api/reports/monthly?month=${encodeURIComponent(targetMonth)}`
        );
        setReport(res);
      } catch (err) {
        showToast(err.message, 'danger');
      }
    },
    [showToast]
  );

  useEffect(() => {
    loadReport(month);
  }, [month, loadReport]);

  const sym = report?.currencySymbol || defaultSymbol;
  const sign = report && Number(report.expenseChangeAmount) > 0 ? '+' : '';
  const csvHref = `/api/reports/export/csv?month=${encodeURIComponent(month)}`;
  const pdfHref = `/api/reports/export/pdf?month=${encodeURIComponent(month)}`;

  return (
    <>
      <Navbar />

      <div className="page-wrap page-wrap--wide">
        <div className="main-card fade-in" role="main">
          <ToastRegion />

          <header className="page-header">
            <h2>Financial Reports</h2>
            <span className="date-badge">
              Monthly summaries, CSV &amp; PDF exports
            </span>
          </header>

          <div className="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
            <div>
              <label
                htmlFor="rep-month"
                className="form-label small fw-bold mb-1"
              >
                Report Month
              </label>
              <input
                type="month"
                id="rep-month"
                className="form-control"
                value={month}
                onChange={(e) => setMonth(e.target.value)}
              />
            </div>
            <div className="d-flex flex-wrap gap-2">
              <a
                id="download-csv-link"
                className="btn btn-secondary btn-compact"
                href={csvHref}
              >
                Export CSV
              </a>
              <a
                id="download-pdf-link"
                className="btn btn-primary btn-compact"
                href={pdfHref}
              >
                Download PDF Report
              </a>
            </div>
          </div>

          {/* KPI Summary */}
          <div className="stat-grid stat-grid--4 mt-0 mb-3">
            <div className="stat-grid__item">
              <div className="label">Income</div>
              <div className="value" id="rep-income">
                {report ? formatMoney(report.totalIncome, sym) : '--'}
              </div>
            </div>
            <div className="stat-grid__item">
              <div className="label">Expenses</div>
              <div className="value" id="rep-expense">
                {report ? formatMoney(report.totalExpense, sym) : '--'}
              </div>
            </div>
            <div className="stat-grid__item">
              <div className="label">Net Savings</div>
              <div className="value" id="rep-savings">
                {report ? formatMoney(report.netSavings, sym) : '--'}
              </div>
            </div>
            <div className="stat-grid__item">
              <div className="label">Savings Rate</div>
              <div className="value" id="rep-pct">
                {report ? `${Number(report.savingsPct).toFixed(1)}%` : '--'}
              </div>
            </div>
          </div>

          <div className="section-card mb-4">
            <h3 className="section-title">Month-over-Month Comparison</h3>
            <p className="mb-0 small" id="rep-comparison">
              {!report ? (
                'Loading...'
              ) : (
                <>
                  <strong>{report.monthLabel}</strong> expenses:{' '}
                  <strong>{formatMoney(report.totalExpense, sym)}</strong>{' '}
                  &middot; Previous month:{' '}
                  <strong>
                    {formatMoney(report.previousMonthExpense, sym)}
                  </strong>{' '}
                  &middot; Change:{' '}
                  <strong>
                    {sign}
                    {formatMoney(report.expenseChangeAmount, sym)} ({sign}
                    {Number(report.expenseChangePct).toFixed(1)}%)
                  </strong>
                </>
              )}
            </p>
          </div>

          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-7">
              <div className="section-card h-100">
                <h3 className="section-title">Category-wise Breakdown</h3>
                <div
                  tabIndex={0}
                  role="region"
                  aria-labelledby="rep-cat-caption"
                  className="table-wrapper"
                >
                  <table className="table spendee-table">
                    <caption id="rep-cat-caption" className="visually-hidden">
                      Category breakdown for selected month
                    </caption>
                    <thead>
                      <tr>
                        <th scope="col">Category</th>
                        <th scope="col" className="text-end">
                          Count
                        </th>
                        <th scope="col" className="text-end">
                          Amount
                        </th>
                        <th scope="col" className="text-end">
                          Share
                        </th>
                      </tr>
                    </thead>
                    <tbody id="rep-cat-tbody">
                      {!report?.categoryBreakdown?.length ? (
                        <tr>
                          <td
                            colSpan={4}
                            className="text-center text-muted py-3"
                          >
                            No category expenses recorded.
                          </td>
                        </tr>
                      ) : (
                        report.categoryBreakdown.map((c, idx) => (
                          <tr key={c.categoryName || idx}>
                            <td>
                              <strong>{c.categoryName}</strong>
                            </td>
                            <td className="text-end">{c.count}</td>
                            <td className="text-end fw-bold">
                              {formatMoney(c.amount, sym)}
                            </td>
                            <td className="text-end">
                              {Number(c.percentage).toFixed(1)}%
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
            <div className="col-12 col-lg-5">
              <div className="section-card h-100">
                <h3 className="section-title">Payment Methods</h3>
                <div id="rep-pm-list">
                  {!report?.paymentMethodBreakdown?.length ? (
                    <p className="small text-muted mb-0">
                      No expenses recorded for this month.
                    </p>
                  ) : (
                    report.paymentMethodBreakdown.map((pm, idx) => (
                      <div
                        key={pm.label || idx}
                        className="d-flex justify-content-between py-2 border-bottom small"
                      >
                        <span>
                          <strong>{pm.label}</strong> ({pm.count})
                        </span>
                        <span
                          className="fw-bold"
                          style={{ color: 'var(--color-primary)' }}
                        >
                          {formatMoney(pm.amount, sym)}
                        </span>
                      </div>
                    ))
                  )}
                </div>
              </div>
            </div>
          </div>

          <div>
            <h3 className="section-title">Monthly Transactions</h3>
            <div
              tabIndex={0}
              role="region"
              aria-labelledby="rep-tx-caption"
              className="table-wrapper"
            >
              <table className="table spendee-table">
                <caption id="rep-tx-caption" className="visually-hidden">
                  Transactions in selected month
                </caption>
                <thead>
                  <tr>
                    <th scope="col">Date</th>
                    <th scope="col">Type</th>
                    <th scope="col">Description</th>
                    <th scope="col">Category</th>
                    <th scope="col">Method</th>
                    <th scope="col" className="text-end">
                      Amount
                    </th>
                  </tr>
                </thead>
                <tbody id="rep-tx-tbody">
                  {!report?.transactions?.length ? (
                    <tr>
                      <td colSpan={6} className="text-center text-muted py-4">
                        No transactions recorded for this month.
                      </td>
                    </tr>
                  ) : (
                    report.transactions.map((tx) => (
                      <tr key={tx.id}>
                        <td className="text-nowrap">{tx.transactionDate}</td>
                        <td>
                          <span
                            className={`badge ${
                              tx.type === 'INCOME'
                                ? 'badge-soft-income'
                                : 'badge-soft-expense'
                            }`}
                          >
                            {tx.type}
                          </span>
                        </td>
                        <td>
                          <strong>{tx.description}</strong>
                        </td>
                        <td>{tx.categoryName}</td>
                        <td>{tx.paymentMethodLabel}</td>
                        <td className="text-end fw-bold">
                          {formatMoney(tx.amount, sym)}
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
    </>
  );
}
