import { useCallback, useEffect, useState } from 'react';
import Navbar from '../components/Navbar';
import ToastRegion from '../components/ToastRegion';
import Modal from '../components/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { apiFetch, formatMoney, todayIso } from '../lib/api';

export default function GroupsPage() {
  const { currencySymbol: defaultSymbol } = useAuth();
  const { showToast } = useToast();

  const [groups, setGroups] = useState([]);
  const [activeGroupId, setActiveGroupId] = useState(null);
  const [activeGroup, setActiveGroup] = useState(null);

  // Create Group Modal
  const [newGroupOpen, setNewGroupOpen] = useState(false);
  const [ngForm, setNgForm] = useState({ name: '', description: '', members: '' });

  // Add Member Modal
  const [addMemberOpen, setAddMemberOpen] = useState(false);
  const [amForm, setAmForm] = useState({ name: '', email: '' });

  // Add Group Expense Modal
  const [addExpOpen, setAddExpOpen] = useState(false);
  const [geForm, setGeForm] = useState({
    description: '',
    totalAmount: '',
    expenseDate: todayIso(),
    paidByMemberId: '',
    splitType: 'EQUAL',
    participantIds: [],
    customSplits: {},
  });

  useEffect(() => {
    document.title = 'Group Expense Splitting — Spendee';
  }, []);

  const loadGroupDetail = useCallback(
    async (groupId) => {
      try {
        const detail = await apiFetch(`/api/groups/${groupId}`);
        setActiveGroup(detail);
      } catch (err) {
        showToast(err.message, 'danger');
      }
    },
    [showToast]
  );

  const loadGroups = useCallback(
    async (selectId) => {
      try {
        const list = await apiFetch('/api/groups');
        const arr = Array.isArray(list) ? list : [];
        setGroups(arr);
        if (!arr.length) {
          setActiveGroupId(null);
          setActiveGroup(null);
          return;
        }
        const nextId =
          selectId && arr.some((g) => g.id === selectId)
            ? selectId
            : activeGroupId && arr.some((g) => g.id === activeGroupId)
            ? activeGroupId
            : arr[0].id;
        setActiveGroupId(nextId);
        await loadGroupDetail(nextId);
      } catch (err) {
        showToast(err.message, 'danger');
      }
    },
    [activeGroupId, loadGroupDetail, showToast]
  );

  useEffect(() => {
    loadGroups();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const sym = activeGroup?.currencySymbol || defaultSymbol;

  const handleSelectGroup = (id) => {
    setActiveGroupId(id);
    loadGroupDetail(id);
  };

  const handleCreateGroup = async (e) => {
    e.preventDefault();
    const members = ngForm.members
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
      .map((name) => ({ name }));
    try {
      const created = await apiFetch('/api/groups', {
        method: 'POST',
        body: JSON.stringify({
          name: ngForm.name.trim(),
          description: ngForm.description.trim(),
          members,
        }),
      });
      setNewGroupOpen(false);
      setNgForm({ name: '', description: '', members: '' });
      showToast('Group created!', 'success');
      await loadGroups(created.id);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleAddMember = async (e) => {
    e.preventDefault();
    try {
      await apiFetch(`/api/groups/${activeGroupId}/members`, {
        method: 'POST',
        body: JSON.stringify({
          name: amForm.name.trim(),
          email: amForm.email.trim(),
        }),
      });
      setAddMemberOpen(false);
      setAmForm({ name: '', email: '' });
      showToast('Member added!', 'success');
      await loadGroups(activeGroupId);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const openAddExpense = () => {
    if (!activeGroup) return;
    const members = activeGroup.members || [];
    const customMap = {};
    members.forEach((m) => {
      customMap[m.id] = '0.00';
    });
    setGeForm({
      description: '',
      totalAmount: '',
      expenseDate: todayIso(),
      paidByMemberId: members[0]?.id ? String(members[0].id) : '',
      splitType: 'EQUAL',
      participantIds: members.map((m) => m.id),
      customSplits: customMap,
    });
    setAddExpOpen(true);
  };

  const toggleParticipant = (memberId) => {
    setGeForm((prev) => ({
      ...prev,
      participantIds: prev.participantIds.includes(memberId)
        ? prev.participantIds.filter((id) => id !== memberId)
        : [...prev.participantIds, memberId],
    }));
  };

  const handleAddExpense = async (e) => {
    e.preventDefault();
    const body = {
      description: geForm.description.trim(),
      totalAmount: Number(geForm.totalAmount),
      paidByMemberId: Number(geForm.paidByMemberId),
      splitType: geForm.splitType,
      expenseDate: geForm.expenseDate,
    };
    if (geForm.splitType === 'EQUAL') {
      body.participantMemberIds = geForm.participantIds;
    } else {
      const customSplits = {};
      Object.entries(geForm.customSplits).forEach(([k, v]) => {
        customSplits[k] = Number(v || 0);
      });
      body.customSplits = customSplits;
    }
    try {
      await apiFetch(`/api/groups/${activeGroupId}/expenses`, {
        method: 'POST',
        body: JSON.stringify(body),
      });
      setAddExpOpen(false);
      showToast('Shared expense added!', 'success');
      await loadGroups(activeGroupId);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleSettleDebt = async (d) => {
    try {
      await apiFetch(`/api/groups/${activeGroupId}/settlements`, {
        method: 'POST',
        body: JSON.stringify({
          fromMemberId: Number(d.fromMemberId),
          toMemberId: Number(d.toMemberId),
          amount: Number(d.amount),
          note: 'Balance settlement',
        }),
      });
      showToast('Payment marked as settled!', 'success');
      await loadGroups(activeGroupId);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleSettleSplit = async (splitId) => {
    try {
      await apiFetch(
        `/api/groups/${activeGroupId}/splits/${splitId}/settle`,
        { method: 'POST' }
      );
      showToast('Split settled!', 'success');
      await loadGroups(activeGroupId);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleDeleteExpense = async (expenseId) => {
    if (!window.confirm('Delete this shared expense?')) return;
    try {
      await apiFetch(
        `/api/groups/${activeGroupId}/expenses/${expenseId}`,
        { method: 'DELETE' }
      );
      showToast('Shared expense deleted.', 'success');
      await loadGroups(activeGroupId);
    } catch (err) {
      showToast(err.message, 'danger');
    }
  };

  const handleDeleteGroup = async () => {
    if (
      !activeGroupId ||
      !window.confirm('Delete this group and all its expenses?')
    )
      return;
    try {
      await apiFetch(`/api/groups/${activeGroupId}`, { method: 'DELETE' });
      showToast('Group deleted.', 'success');
      setActiveGroupId(null);
      setActiveGroup(null);
      await loadGroups();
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
            <h2>Group Expense Splitting</h2>
            <span className="date-badge">
              Shared bills &amp; instant settlements
            </span>
          </header>

          <div className="row g-3">
            {/* Left: Groups List */}
            <div className="col-12 col-lg-3 col-xl-2">
              <div className="section-card h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h3 className="section-title mb-0">Your Groups</h3>
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => setNewGroupOpen(true)}
                  >
                    + New
                  </button>
                </div>
                <div id="groups-list" className="d-flex flex-column gap-2">
                  {groups.length === 0 ? (
                    <p className="small text-muted mb-0">
                      No groups yet. Click &quot;+ New&quot; to create one.
                    </p>
                  ) : (
                    groups.map((g) => (
                      <div
                        key={g.id}
                        className={`group-pill ${
                          g.id === activeGroupId ? 'active' : ''
                        }`}
                        tabIndex={0}
                        role="button"
                        onClick={() => handleSelectGroup(g.id)}
                        onKeyDown={(e) => {
                          if (e.key === 'Enter' || e.key === ' ') {
                            e.preventDefault();
                            handleSelectGroup(g.id);
                          }
                        }}
                      >
                        <div
                          className="fw-bold"
                          style={{ color: 'var(--color-navy)' }}
                        >
                          {g.name}
                        </div>
                        <div className="small text-muted">
                          {g.memberCount} member(s) &middot; {g.expenseCount}{' '}
                          expense(s)
                        </div>
                        <div
                          className="small fw-semibold mt-1"
                          style={{ color: 'var(--color-primary)' }}
                        >
                          Pending:{' '}
                          {formatMoney(g.pendingBalanceTotal, defaultSymbol)}
                        </div>
                      </div>
                    ))
                  )}
                </div>
              </div>
            </div>

            {/* Right: Selected Group Workspace */}
            <div className="col-12 col-lg-9 col-xl-10">
              {!activeGroup ? (
                <div
                  id="group-empty-panel"
                  className="section-card text-center py-5"
                >
                  <div className="empty-state__icon" aria-hidden="true">
                    &#128101;
                  </div>
                  <p className="mb-0 text-muted">
                    Select a group or create a new group to start splitting
                    expenses.
                  </p>
                </div>
              ) : (
                <div id="group-detail-panel">
                  <div className="section-card mb-3">
                    <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
                      <div>
                        <h3 className="section-title mb-0" id="gd-name">
                          {activeGroup.name}
                        </h3>
                        <div className="small text-muted" id="gd-desc">
                          {activeGroup.description || ''}
                        </div>
                      </div>
                      <div className="d-flex flex-wrap gap-2">
                        <button
                          type="button"
                          id="open-add-member-btn"
                          className="btn btn-outline-primary btn-sm"
                          onClick={() => {
                            setAmForm({ name: '', email: '' });
                            setAddMemberOpen(true);
                          }}
                        >
                          + Member
                        </button>
                        <button
                          type="button"
                          id="open-add-gexp-btn"
                          className="btn btn-primary btn-sm"
                          onClick={openAddExpense}
                        >
                          + Split Expense
                        </button>
                        <button
                          type="button"
                          id="del-group-btn"
                          className="btn btn-outline-danger btn-sm"
                          onClick={handleDeleteGroup}
                        >
                          Delete Group
                        </button>
                      </div>
                    </div>

                    <div
                      className="d-flex flex-wrap gap-2 mb-2"
                      id="gd-members-badges"
                    >
                      {(activeGroup.members || []).map((m) => (
                        <span key={m.id} className="badge badge-soft-primary">
                          {m.name}
                          {m.owner ? ' (You)' : ''}
                        </span>
                      ))}
                    </div>
                    <div
                      className="small fw-bold"
                      style={{ color: 'var(--color-navy)' }}
                    >
                      Total Group Spend:{' '}
                      <span id="gd-total-spent">
                        {formatMoney(activeGroup.totalSpent, sym)}
                      </span>
                    </div>
                  </div>

                  <div className="row g-3 mb-3">
                    {/* Pending Balances (Who Owes Whom) */}
                    <div className="col-12 col-md-5">
                      <div className="section-card h-100">
                        <h4 className="section-title">Pending Balances</h4>
                        <div id="gd-pending-debts">
                          {!activeGroup.pendingBalances?.length ? (
                            <p className="small text-success fw-semibold mb-0">
                              All balances are settled!
                            </p>
                          ) : (
                            activeGroup.pendingBalances.map((d, idx) => (
                              <div
                                key={`${d.fromMemberId}-${d.toMemberId}-${idx}`}
                                className="d-flex flex-wrap justify-content-between align-items-center py-2 border-bottom gap-2"
                              >
                                <span className="small">
                                  <strong>{d.fromMemberName}</strong> owes{' '}
                                  <strong>{d.toMemberName}</strong>{' '}
                                  <strong
                                    className="ms-1"
                                    style={{ color: 'var(--color-danger)' }}
                                  >
                                    {formatMoney(d.amount, sym)}
                                  </strong>
                                </span>
                                <button
                                  type="button"
                                  className="btn btn-sm btn-success"
                                  onClick={() => handleSettleDebt(d)}
                                >
                                  Mark Settled
                                </button>
                              </div>
                            ))
                          )}
                        </div>
                      </div>
                    </div>

                    {/* Member Net Balances */}
                    <div className="col-12 col-md-7">
                      <div className="section-card h-100">
                        <h4 className="section-title">Member Summary</h4>
                        <div
                          tabIndex={0}
                          role="region"
                          aria-labelledby="mb-caption"
                          className="table-wrapper"
                        >
                          <table className="table spendee-table">
                            <caption id="mb-caption" className="visually-hidden">
                              Group member balances
                            </caption>
                            <thead>
                              <tr>
                                <th scope="col">Member</th>
                                <th scope="col" className="text-end">
                                  Paid
                                </th>
                                <th scope="col" className="text-end">
                                  Share
                                </th>
                                <th scope="col" className="text-end">
                                  Net Balance
                                </th>
                              </tr>
                            </thead>
                            <tbody id="gd-balances-tbody">
                              {(activeGroup.memberBalances || []).map((b) => {
                                const net = Number(b.netBalance || 0);
                                const netClass =
                                  net > 0
                                    ? 'text-success'
                                    : net < 0
                                    ? 'text-danger'
                                    : '';
                                return (
                                  <tr key={b.memberId}>
                                    <td>
                                      <strong>{b.memberName}</strong>
                                    </td>
                                    <td className="text-end">
                                      {formatMoney(b.totalPaid, sym)}
                                    </td>
                                    <td className="text-end">
                                      {formatMoney(b.totalShare, sym)}
                                    </td>
                                    <td className={`text-end fw-bold ${netClass}`}>
                                      {net > 0 ? '+' : ''}
                                      {formatMoney(b.netBalance, sym)}
                                    </td>
                                  </tr>
                                );
                              })}
                            </tbody>
                          </table>
                        </div>
                      </div>
                    </div>
                  </div>

                  <div className="row g-3">
                    {/* Group Expenses */}
                    <div className="col-12 col-md-7">
                      <div className="section-card h-100">
                        <h4 className="section-title">Shared Expenses</h4>
                        <div
                          id="gd-expenses-list"
                          className="d-flex flex-column gap-2"
                        >
                          {!activeGroup.expenses?.length ? (
                            <p className="small text-muted mb-0">
                              No shared expenses recorded yet.
                            </p>
                          ) : (
                            activeGroup.expenses.map((ex) => (
                              <div key={ex.id} className="budget-card">
                                <div className="d-flex justify-content-between align-items-start mb-1">
                                  <div>
                                    <strong style={{ color: 'var(--color-navy)' }}>
                                      {ex.description}
                                    </strong>
                                    <div className="small text-muted">
                                      {ex.expenseDate} &middot; Paid by{' '}
                                      <strong>{ex.paidByMemberName}</strong> (
                                      {ex.splitType})
                                    </div>
                                  </div>
                                  <div className="d-flex align-items-center gap-2">
                                    <span
                                      className="fw-bold"
                                      style={{ color: 'var(--color-primary)' }}
                                    >
                                      {formatMoney(ex.totalAmount, sym)}
                                    </span>
                                    <button
                                      type="button"
                                      className="btn btn-sm btn-outline-danger"
                                      onClick={() => handleDeleteExpense(ex.id)}
                                    >
                                      &times;
                                    </button>
                                  </div>
                                </div>
                                <div className="border-top mt-2 pt-1">
                                  {(ex.splits || []).map((s) => (
                                    <div
                                      key={s.id}
                                      className="d-flex justify-content-between align-items-center small py-1"
                                    >
                                      <span>
                                        {s.memberName}:{' '}
                                        {formatMoney(s.shareAmount, sym)}
                                      </span>
                                      {s.settled ? (
                                        <span className="badge bg-success">
                                          Settled
                                        </span>
                                      ) : (
                                        <button
                                          type="button"
                                          className="btn btn-sm btn-outline-success py-0 px-2"
                                          onClick={() => handleSettleSplit(s.id)}
                                        >
                                          Settle
                                        </button>
                                      )}
                                    </div>
                                  ))}
                                </div>
                              </div>
                            ))
                          )}
                        </div>
                      </div>
                    </div>

                    {/* Settled History */}
                    <div className="col-12 col-md-5">
                      <div className="section-card h-100">
                        <h4 className="section-title">Settled History</h4>
                        <div id="gd-settlements-list">
                          {!activeGroup.settlements?.length ? (
                            <p className="small text-muted mb-0">
                              No settlements recorded yet.
                            </p>
                          ) : (
                            activeGroup.settlements.map((s) => (
                              <div
                                key={s.id}
                                className="small py-1 border-bottom d-flex justify-content-between"
                              >
                                <span>
                                  <strong>{s.fromMemberName}</strong> paid{' '}
                                  <strong>{s.toMemberName}</strong>
                                </span>
                                <span className="fw-bold text-success">
                                  {formatMoney(s.amount, sym)}
                                </span>
                              </div>
                            ))
                          )}
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Create Group Modal */}
      <Modal
        open={newGroupOpen}
        onClose={() => setNewGroupOpen(false)}
        id="newGroupModal"
        title="Create Expense Group"
      >
        <form id="new-group-form" onSubmit={handleCreateGroup}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="ng-name" className="form-label fw-bold">
                Group Name
              </label>
              <input
                type="text"
                id="ng-name"
                className="form-control"
                maxLength={120}
                required
                placeholder="e.g. Goa Trip, Flatmates"
                value={ngForm.name}
                onChange={(e) =>
                  setNgForm((p) => ({ ...p, name: e.target.value }))
                }
              />
            </div>
            <div className="mb-3">
              <label htmlFor="ng-desc" className="form-label fw-bold">
                Description (Optional)
              </label>
              <input
                type="text"
                id="ng-desc"
                className="form-control"
                maxLength={255}
                placeholder="Shared bills and outings"
                value={ngForm.description}
                onChange={(e) =>
                  setNgForm((p) => ({ ...p, description: e.target.value }))
                }
              />
            </div>
            <div>
              <label htmlFor="ng-members" className="form-label fw-bold">
                Other Members (comma-separated)
              </label>
              <input
                type="text"
                id="ng-members"
                className="form-control"
                placeholder="e.g. Rahul, Priya, Arjun"
                value={ngForm.members}
                onChange={(e) =>
                  setNgForm((p) => ({ ...p, members: e.target.value }))
                }
              />
              <div className="form-text">
                You are automatically added as a member.
              </div>
            </div>
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setNewGroupOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary btn-compact">
              Create Group
            </button>
          </div>
        </form>
      </Modal>

      {/* Add Member Modal */}
      <Modal
        open={addMemberOpen}
        onClose={() => setAddMemberOpen(false)}
        id="addMemberModal"
        title="Add Group Member"
      >
        <form id="add-member-form" onSubmit={handleAddMember}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="am-name" className="form-label fw-bold">
                Member Name
              </label>
              <input
                type="text"
                id="am-name"
                className="form-control"
                maxLength={80}
                required
                value={amForm.name}
                onChange={(e) =>
                  setAmForm((p) => ({ ...p, name: e.target.value }))
                }
              />
            </div>
            <div>
              <label htmlFor="am-email" className="form-label fw-bold">
                Email (Optional)
              </label>
              <input
                type="email"
                id="am-email"
                className="form-control"
                maxLength={120}
                value={amForm.email}
                onChange={(e) =>
                  setAmForm((p) => ({ ...p, email: e.target.value }))
                }
              />
            </div>
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setAddMemberOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary btn-compact">
              Add Member
            </button>
          </div>
        </form>
      </Modal>

      {/* Add Group Expense Modal */}
      <Modal
        open={addExpOpen}
        onClose={() => setAddExpOpen(false)}
        id="addGExpModal"
        title="Record Shared Expense"
      >
        <form id="add-gexp-form" onSubmit={handleAddExpense}>
          <div className="modal-body">
            <div className="mb-3">
              <label htmlFor="ge-desc" className="form-label fw-bold">
                Description
              </label>
              <input
                type="text"
                id="ge-desc"
                className="form-control"
                maxLength={200}
                required
                placeholder="e.g. Dinner, Cab fare"
                value={geForm.description}
                onChange={(e) =>
                  setGeForm((p) => ({ ...p, description: e.target.value }))
                }
              />
            </div>
            <div className="row g-2 mb-3">
              <div className="col-6">
                <label htmlFor="ge-amount" className="form-label fw-bold">
                  Total Amount
                </label>
                <input
                  type="number"
                  id="ge-amount"
                  className="form-control"
                  min="0.01"
                  step="0.01"
                  required
                  value={geForm.totalAmount}
                  onChange={(e) =>
                    setGeForm((p) => ({ ...p, totalAmount: e.target.value }))
                  }
                />
              </div>
              <div className="col-6">
                <label htmlFor="ge-date" className="form-label fw-bold">
                  Date
                </label>
                <input
                  type="date"
                  id="ge-date"
                  className="form-control"
                  required
                  value={geForm.expenseDate}
                  onChange={(e) =>
                    setGeForm((p) => ({ ...p, expenseDate: e.target.value }))
                  }
                />
              </div>
            </div>
            <div className="row g-2 mb-3">
              <div className="col-6">
                <label htmlFor="ge-payer" className="form-label fw-bold">
                  Paid By
                </label>
                <select
                  id="ge-payer"
                  className="form-select"
                  required
                  value={geForm.paidByMemberId}
                  onChange={(e) =>
                    setGeForm((p) => ({ ...p, paidByMemberId: e.target.value }))
                  }
                >
                  {(activeGroup?.members || []).map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="col-6">
                <label htmlFor="ge-split-type" className="form-label fw-bold">
                  Split Type
                </label>
                <select
                  id="ge-split-type"
                  className="form-select"
                  required
                  value={geForm.splitType}
                  onChange={(e) =>
                    setGeForm((p) => ({ ...p, splitType: e.target.value }))
                  }
                >
                  <option value="EQUAL">Equal Split</option>
                  <option value="CUSTOM">Custom Split</option>
                </select>
              </div>
            </div>

            {geForm.splitType === 'EQUAL' ? (
              <div id="ge-equal-box">
                <label className="form-label fw-bold small">Participants</label>
                <div
                  id="ge-participants"
                  className="d-flex flex-column gap-1"
                >
                  {(activeGroup?.members || []).map((m) => (
                    <div key={m.id} className="form-check">
                      <input
                        className="form-check-input ge-part-cb"
                        type="checkbox"
                        id={`part-${m.id}`}
                        checked={geForm.participantIds.includes(m.id)}
                        onChange={() => toggleParticipant(m.id)}
                      />
                      <label
                        className="form-check-label small"
                        htmlFor={`part-${m.id}`}
                      >
                        {m.name}
                      </label>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              <div id="ge-custom-box">
                <label className="form-label fw-bold small">
                  Custom Shares (must equal total)
                </label>
                <div
                  id="ge-custom-inputs"
                  className="d-flex flex-column gap-2"
                >
                  {(activeGroup?.members || []).map((m) => (
                    <div key={m.id} className="input-group input-group-sm">
                      <span
                        className="input-group-text"
                        style={{ minWidth: '110px' }}
                      >
                        {m.name}
                      </span>
                      <input
                        type="number"
                        className="form-control ge-custom-input"
                        min="0"
                        step="0.01"
                        value={geForm.customSplits[m.id] ?? '0.00'}
                        onChange={(e) =>
                          setGeForm((p) => ({
                            ...p,
                            customSplits: {
                              ...p.customSplits,
                              [m.id]: e.target.value,
                            },
                          }))
                        }
                      />
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => setAddExpOpen(false)}
            >
              Cancel
            </button>
            <button type="submit" className="btn btn-primary btn-compact">
              Save Shared Expense
            </button>
          </div>
        </form>
      </Modal>
    </>
  );
}
