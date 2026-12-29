import { useCallback, useEffect, useState } from 'react';
import Navbar from '../components/Navbar';
import ToastRegion from '../components/ToastRegion';
import Modal from '../components/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { PAYMENT_METHODS, apiFetch, formatMoney, todayIso } from '../lib/api';

const EMPTY_FILTERS = {
  search: '',
  type: '',
  categoryId: '',
  paymentMethod: '',
  startDate: '',
  endDate: '',
  minAmount: '',
  maxAmount: '',
};

export default function TransactionsPage() {
  const { currencySymbol: defaultSymbol } = useAuth();
  const { showToast } = useToast();

  const [categories, setCategories] = useState([]);
  const [items, setItems] = useState([]);
  const [sym, setSym] = useState(defaultSymbol);
  const [filteredIncome, setFilteredIncome] = useState(0);
  const [filteredExpense, setFilteredExpense] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState(EMPTY_FILTERS);
  const [queryState, setQueryState] = useState({
    page: 0,
    size: 10,
    sortBy: 'transactionDate',
    sortDir: 'desc',
  });
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  // Transaction Modal
  const [txModalOpen, setTxModalOpen] = useState(false);
  const [txSaving, setTxSaving] = useState(false);
  const [txForm, setTxForm] = useState({
    id: '',
    type: 'EXPENSE',
    description: '',
    amount: '',
    transactionDate: todayIso(),
    categoryId: '',
    paymentMethod: 'UPI',
  });

  // Categories Modal
  const [catModalOpen, setCatModalOpen] = useState(false);
  const [catName, setCatName] = useState('');
  const [catType, setCatType] = useState('EXPENSE');

  useEffect(() => {
    document.title = 'Transactions — FinBuddy';
  }, []);

  useEffect(() => {
    setSym(defaultSymbol);
  }, [defaultSymbol]);

  const loadCategories = useCallback(async () => {
    try {
      const data = await apiFetch('/api/categories');
      setCategories(Array.isArray(data) ? data : []);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  }, [showToast]);

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    const params = new URLSearchParams({
      page: String(queryState.page),
      size: String(queryState.size),
      sortBy: queryState.sortBy,
      sortDir: queryState.sortDir,
    });
    Object.entries(appliedFilters).forEach(([k, v]) => {
      const trimmed = String(v || '').trim();
      if (trimmed) params.set(k, trimmed);
    });
    try {
      const data = await apiFetch(`/api/transactions?${params.toString()}`);
      setItems(data.content || []);
      if (data.currencySymbol) setSym(data.currencySymbol);
      setFilteredIncome(data.filteredIncomeTotal || 0);
      setFilteredExpense(data.filteredExpenseTotal || 0);
      setTotalPages(Math.max(1, data.totalPages || 1));
      setTotalElements(data.totalElements || 0);
    } catch (err) {
      setLoadError(err.message);
    } finally {
      setLoading(false);
    }
  }, [queryState, appliedFilters]);

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  useEffect(() => {
    loadTransactions();
  }, [loadTransactions]);

  const modalCategories = categories.filter((c) => c.type === txForm.type);

  const openAddTx = () => {
    const defaultCats = categories.filter((c) => c.type === 'EXPENSE');
    setTxForm({
      id: '',
      type: 'EXPENSE',
      description: '',
      amount: '',
      transactionDate: todayIso(),
      categoryId: defaultCats[0]?.id ? String(defaultCats[0].id) : '',
      paymentMethod: 'UPI',
    });
    setTxModalOpen(true);
  };

  const openEditTx = (tx) => {
    setTxForm({
      id: String(tx.id),
      type: tx.type,
      description: tx.description,
      amount: String(tx.amount),
      transactionDate: tx.transactionDate,
      categoryId: tx.categoryId ? String(tx.categoryId) : '',
      paymentMethod: tx.paymentMethod,
    });
    setTxModalOpen(true);
  };

  const handleTxTypeChange = (nextType) => {
    const filtered = categories.filter((c) => c.type === nextType);
    setTxForm((prev) => ({
      ...prev,
      type: nextType,
      categoryId: filtered.some((c) => String(c.id) === prev.categoryId)
        ? prev.categoryId
        : filtered[0]?.id
        ? String(filtered[0].id)
        : '',
    }));
  };

  const handleTxSubmit = async (e) => {
    e.preventDefault();
    const body = {
      type: txForm.type,
      description: txForm.description.trim(),
      amount: Number(txForm.amount),
      categoryId: txForm.categoryId ? Number(txForm.categoryId) : null,
      paymentMethod: txForm.paymentMethod,
      transactionDate: txForm.transactionDate,
    };
    setTxSaving(true);
    try {
      if (txForm.id) {
        await apiFetch(`/api/transactions/${txForm.id}`, {
          method: 'PUT',
          body: JSON.stringify(body),
        });
        showToast('Transaction updated successfully!', 'success');
      } else {
        await apiFetch('/api/transactions', {
          method: 'POST',
          body: JSON.stringify(body),
        });
        showToast('Transaction added successfully!', 'success');
      }
      setTxModalOpen(false);
      await loadTransactions();
    } catch (err) {
      showToast(err.message, 'danger');
    } finally {
      setTxSaving(false);
    }
  };

  const handleDeleteTx = async (id) => {
    if (!window.confirm('Delete this transaction?')) return;
    try {
      await apiFetch(`/api/transactions/${id}`, { method: 'DELETE' });
      showToast('Transaction deleted.', 'success');
      await loadTransactions();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleSort = (field) => {
    setQueryState((prev) => ({
      ...prev,
      sortBy: field,
      sortDir: prev.sortBy === field && prev.sortDir === 'desc' ? 'asc' : 'desc',
      page: 0,
    }));
  };

  const handleFilterSubmit = (e) => {
    e.preventDefault();
    setQueryState((prev) => ({ ...prev, page: 0 }));
    setAppliedFilters({ ...filters });
  };

  const handleFilterReset = () => {
    setFilters(EMPTY_FILTERS);
    setAppliedFilters(EMPTY_FILTERS);
    setQueryState((prev) => ({ ...prev, page: 0 }));
  };

  const handleAddCategory = async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/api/categories', {
        method: 'POST',
        body: JSON.stringify({ name: catName.trim(), type: catType }),
      });
      setCatName('');
      showToast('Category added!', 'success');
      await loadCategories();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleDeleteCategory = async (id) => {
    try {
      await apiFetch(`/api/categories/${id}`, { method: 'DELETE' });
      showToast('Category deleted.', 'success');
      await loadCategories();
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const ariaSortFor = (field) =>
    queryState.sortBy === field
      ? queryState.sortDir === 'asc'
        ? 'ascending'
        : 'descending'
      : undefined;

  return (
    <>
      <Navbar />

      <div className="page-wrap page-wrap--wide">
        <div className="main-card fade-in" role="main">
          <ToastRegion />

          <header className="page-header">
            <h2>Transactions</h2>
            <span className="date-badge">Income &amp; expense ledger</span>
          </header>

          {/* Quick Actions & Filtered Totals */}
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
            <div className="d-flex flex-wrap gap-2">
              <button
                type="button"
                id="open-add-tx-btn"
                className="btn btn-primary btn-compact"
                onClick={openAddTx}
              >
                + Add Transaction
              </button>
              <button
                type="button"
                className="btn btn-secondary btn-compact"
                onClick={() => setCatModalOpen(true)}
              >
                Manage Categories
              </button>
            </div>
            <div className="d-flex flex-wrap gap-3 small fw-bold">
              <span style={{ color: 'var(--color-success)' }}>
                Filtered Income:{' '}
                <span id="sum-income">{formatMoney(filteredIncome, sym)}</span>
              </span>
              <span style={{ color: 'var(--color-danger)' }}>
                Filtered Expense:{' '}
                <span id="sum-expense">{formatMoney(filteredExpense, sym)}</span>
              </span>
            </div>
          </div>

          {/* Search & Filters */}
          <search>
            <form
              id="tx-filter-form"
              className="section-card mb-3"
              aria-label="Filter transactions"
              onSubmit={handleFilterSubmit}
            >
              <div className="row g-2">
                <div className="col-12 col-md-4">
                  <label htmlFor="f-search" className="form-label small fw-bold mb-1">
                    Search description
                  </label>
                  <input
                    type="search"
                    id="f-search"
                    className="form-control"
                    placeholder="e.g. Groceries, Salary..."
                    value={filters.search}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, search: e.target.value }))
                    }
                  />
                </div>
                <div className="col-6 col-md-2">
                  <label htmlFor="f-type" className="form-label small fw-bold mb-1">
                    Type
                  </label>
                  <select
                    id="f-type"
                    className="form-select"
                    value={filters.type}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, type: e.target.value }))
                    }
                  >
                    <option value="">All Types</option>
                    <option value="EXPENSE">Expense</option>
                    <option value="INCOME">Income</option>
                  </select>
                </div>
                <div className="col-6 col-md-3">
                  <label
                    htmlFor="f-category"
                    className="form-label small fw-bold mb-1"
                  >
                    Category
                  </label>
                  <select
                    id="f-category"
                    className="form-select"
                    value={filters.categoryId}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, categoryId: e.target.value }))
                    }
                  >
                    <option value="">All Categories</option>
                    {categories.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name} ({c.type})
                      </option>
                    ))}
                  </select>
                </div>
                <div className="col-6 col-md-3">
                  <label htmlFor="f-method" className="form-label small fw-bold mb-1">
                    Payment Method
                  </label>
                  <select
                    id="f-method"
                    className="form-select"
                    value={filters.paymentMethod}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, paymentMethod: e.target.value }))
                    }
                  >
                    <option value="">All Methods</option>
                    {PAYMENT_METHODS.map((pm) => (
                      <option key={pm.value} value={pm.value}>
                        {pm.label}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="col-6 col-md-3">
                  <label htmlFor="f-start" className="form-label small fw-bold mb-1">
                    From Date
                  </label>
                  <input
                    type="date"
                    id="f-start"
                    className="form-control"
                    value={filters.startDate}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, startDate: e.target.value }))
                    }
                  />
                </div>
                <div className="col-6 col-md-3">
                  <label htmlFor="f-end" className="form-label small fw-bold mb-1">
                    To Date
                  </label>
                  <input
                    type="date"
                    id="f-end"
                    className="form-control"
                    value={filters.endDate}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, endDate: e.target.value }))
                    }
                  />
                </div>
                <div className="col-6 col-md-2">
                  <label htmlFor="f-min" className="form-label small fw-bold mb-1">
                    Min Amount
                  </label>
                  <input
                    type="number"
                    id="f-min"
                    className="form-control"
                    min="0"
                    step="0.01"
                    placeholder="0.00"
                    value={filters.minAmount}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, minAmount: e.target.value }))
                    }
                  />
                </div>
                <div className="col-6 col-md-2">
                  <label htmlFor="f-max" className="form-label small fw-bold mb-1">
                    Max Amount
                  </label>
                  <input
                    type="number"
                    id="f-max"
                    className="form-control"
                    min="0"
                    step="0.01"
                    placeholder="Any"
                    value={filters.maxAmount}
                    onChange={(e) =>
                      setFilters((p) => ({ ...p, maxAmount: e.target.value }))
                    }
                  />
                </div>
                <div className="col-12 col-md-2 d-flex align-items-end gap-2">
                  <button
                    type="submit"
                    className="btn btn-primary btn-compact flex-grow-1"
                  >
                    Apply
                  </button>
                  <button
                    type="button"
                    id="f-reset"
                    className="btn btn-outline-secondary btn-sm py-2"
                    onClick={handleFilterReset}
                  >
                    Reset
                  </button>
                </div>
              </div>
            </form>
          </search>

          <div
            id="tx-status"
            className="visually-hidden"
            role="status"
            aria-live="polite"
          >
            Loaded {items.length} transactions
          </div>

          {/* Transactions Table */}
          <div
            tabIndex={0}
            role="region"
            aria-labelledby="tx-table-caption"
            className="table-wrapper"
          >
            <table className="table spendee-table" id="tx-table">
              <caption id="tx-table-caption" className="visually-hidden">
                Transaction History
              </caption>
              <thead>
                <tr>
                  <th
                    scope="col"
                    id="th-date"
                    aria-sort={ariaSortFor('transactionDate')}
                  >
                    <button
                      type="button"
                      className="sort-btn"
                      aria-description="Sortable"
                      onClick={() => handleSort('transactionDate')}
                    >
                      Date <span aria-hidden="true">&#8597;</span>
                    </button>
                  </th>
                  <th scope="col">Type</th>
                  <th scope="col">Description</th>
                  <th scope="col">Category</th>
                  <th scope="col">Method</th>
                  <th scope="col" id="th-amount" aria-sort={ariaSortFor('amount')}>
                    <button
                      type="button"
                      className="sort-btn justify-content-end"
                      aria-description="Sortable"
                      onClick={() => handleSort('amount')}
                    >
                      Amount <span aria-hidden="true">&#8597;</span>
                    </button>
                  </th>
                  <th scope="col" className="text-end">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody id="tx-tbody">
                {loading && (
                  <tr>
                    <td colSpan={7} className="text-center py-4 text-muted">
                      Loading...
                    </td>
                  </tr>
                )}
                {!loading && loadError && (
                  <tr>
                    <td colSpan={7} className="text-danger text-center py-3">
                      {loadError}
                    </td>
                  </tr>
                )}
                {!loading && !loadError && items.length === 0 && (
                  <tr>
                    <td colSpan={7}>
                      <div className="empty-state py-4">
                        <div className="empty-state__icon" aria-hidden="true">
                          &#128221;
                        </div>
                        <p>No matching transactions found.</p>
                      </div>
                    </td>
                  </tr>
                )}
                {!loading &&
                  !loadError &&
                  items.map((tx) => (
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
                        {tx.recurring && (
                          <>
                            {' '}
                            <span className="badge badge-soft-primary">
                              Recurring
                            </span>
                          </>
                        )}
                      </td>
                      <td>{tx.categoryName}</td>
                      <td>{tx.paymentMethodLabel}</td>
                      <td className="text-end fw-bold text-nowrap">
                        {formatMoney(tx.amount, sym)}
                      </td>
                      <td className="text-end text-nowrap">
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-primary me-1"
                          onClick={() => openEditTx(tx)}
                        >
                          Edit
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-danger"
                          onClick={() => handleDeleteTx(tx.id)}
                        >
                          &times;
                        </button>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>

          {/* Pagination */}
          <div className="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
            <span id="tx-page-info" className="small text-muted">
              Page {queryState.page + 1} of {totalPages} ({totalElements} record
              {totalElements === 1 ? '' : 's'})
            </span>
            <div className="d-flex gap-2">
              <button
                type="button"
                id="prev-page-btn"
                className="btn btn-sm btn-outline-secondary"
                disabled={queryState.page <= 0}
                onClick={() =>
                  setQueryState((p) => ({ ...p, page: Math.max(0, p.page - 1) }))
                }
              >
                Previous
              </button>
              <button
                type="button"
                id="next-page-btn"
                className="btn btn-sm btn-outline-secondary"
                disabled={queryState.page + 1 >= totalPages}
                onClick={() =>
                  setQueryState((p) => ({ ...p, page: p.page + 1 }))
                }
              >
                Next
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Add / Edit Transaction Modal */}
      <Modal
        open={txModalOpen}
        onClose={() => setTxModalOpen(false)}
        id="txModal"
        title={txForm.id ? 'Edit Transaction' : 'Add Transaction'}
      >
        <form id="tx-form" onSubmit={handleTxSubmit}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="tx-type" className="form-label fw-bold">
                Type
              </label>
              <select
                id="tx-type"
                className="form-select"
                required
                value={txForm.type}
                onChange={(e) => handleTxTypeChange(e.target.value)}
              >
                <option value="EXPENSE">Expense</option>
                <option value="INCOME">Income</option>
              </select>
            </div>
            <div className="mb-3">
              <label htmlFor="tx-desc" className="form-label fw-bold">
                Description
              </label>
              <input
                type="text"
                id="tx-desc"
                className="form-control"
                maxLength={200}
                required
                placeholder="e.g. Grocery shopping"
                value={txForm.description}
                onChange={(e) =>
                  setTxForm((p) => ({ ...p, description: e.target.value }))
                }
              />
            </div>
            <div className="row g-2 mb-3">
              <div className="col-6">
                <label htmlFor="tx-amount" className="form-label fw-bold">
                  Amount
                </label>
                <input
                  type="number"
                  id="tx-amount"
                  className="form-control"
                  min="0.01"
                  step="0.01"
                  required
                  placeholder="0.00"
                  value={txForm.amount}
                  onChange={(e) =>
                    setTxForm((p) => ({ ...p, amount: e.target.value }))
                  }
                />
              </div>
              <div className="col-6">
                <label htmlFor="tx-date" className="form-label fw-bold">
                  Date
                </label>
                <input
                  type="date"
                  id="tx-date"
                  className="form-control"
                  required
                  value={txForm.transactionDate}
                  onChange={(e) =>
                    setTxForm((p) => ({ ...p, transactionDate: e.target.value }))
                  }
                />
              </div>
            </div>
            <div className="row g-2">
              <div className="col-6">
                <label htmlFor="tx-category" className="form-label fw-bold">
                  Category
                </label>
                <select
                  id="tx-category"
                  className="form-select"
                  value={txForm.categoryId}
                  onChange={(e) =>
                    setTxForm((p) => ({ ...p, categoryId: e.target.value }))
                  }
                >
                  {modalCategories.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="col-6">
                <label htmlFor="tx-method" className="form-label fw-bold">
                  Payment Method
                </label>
                <select
                  id="tx-method"
                  className="form-select"
                  required
                  value={txForm.paymentMethod}
                  onChange={(e) =>
                    setTxForm((p) => ({ ...p, paymentMethod: e.target.value }))
                  }
                >
                  <option value="UPI">UPI</option>
                  <option value="CASH">Cash</option>
                  <option value="DEBIT_CARD">Debit Card</option>
                  <option value="CREDIT_CARD">Credit Card</option>
                  <option value="BANK_TRANSFER">Bank Transfer</option>
                </select>
              </div>
            </div>
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setTxModalOpen(false)}
            >
              Cancel
            </button>
            <button
              type="submit"
              id="tx-save-btn"
              className="btn btn-primary btn-compact"
              disabled={txSaving}
            >
              Save Transaction
            </button>
          </div>
        </form>
      </Modal>

      {/* Manage Custom Categories Modal */}
      <Modal
        open={catModalOpen}
        onClose={() => setCatModalOpen(false)}
        id="categoryModal"
        title="Custom Categories"
      >
        <div className="modal-body">
          <form id="cat-form" className="row g-2 mb-3" onSubmit={handleAddCategory}>
            <div className="col-6">
              <label htmlFor="cat-name" className="visually-hidden">
                Category name
              </label>
              <input
                type="text"
                id="cat-name"
                className="form-control"
                maxLength={60}
                required
                placeholder="New category name"
                value={catName}
                onChange={(e) => setCatName(e.target.value)}
              />
            </div>
            <div className="col-4">
              <label htmlFor="cat-type" className="visually-hidden">
                Type
              </label>
              <select
                id="cat-type"
                className="form-select"
                value={catType}
                onChange={(e) => setCatType(e.target.value)}
              >
                <option value="EXPENSE">Expense</option>
                <option value="INCOME">Income</option>
              </select>
            </div>
            <div className="col-2 d-grid">
              <button type="submit" className="btn btn-primary btn-compact">
                Add
              </button>
            </div>
          </form>
          <ul
            id="cat-list"
            className="list-group list-group-flush"
            style={{ maxHeight: '280px', overflowY: 'auto' }}
          >
            {categories.map((c) => (
              <li
                key={c.id}
                className="list-group-item d-flex justify-content-between align-items-center"
              >
                <span>
                  <strong style={{ color: 'var(--color-navy)' }}>{c.name}</strong>
                  <span className="badge badge-soft-primary ms-1">{c.type}</span>
                </span>
                {c.isDefault ? (
                  <span className="small text-muted">Default</span>
                ) : (
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-danger"
                    onClick={() => handleDeleteCategory(c.id)}
                  >
                    &times;
                  </button>
                )}
              </li>
            ))}
          </ul>
        </div>
      </Modal>
    </>
  );
}
