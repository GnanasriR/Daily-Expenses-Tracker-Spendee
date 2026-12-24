import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import FlashAlert from '../components/FlashAlert';
import { useAuth } from '../context/AuthContext';
import { CURRENCY_OPTIONS, GOAL_OPTIONS, postForm } from '../lib/api';

export default function EditDetailsPage() {
  const { user: authUser, flash, setFlash, clearFlash, refreshAuth } = useAuth();
  const user = authUser || {};
  const [form, setForm] = useState({
    full_name: user.fullName || '',
    dob: user.dob || '',
    phone: user.phone || '',
    occupation: user.occupation || '',
    income: user.income || '',
    monthly_expenses: user.monthlyExpenses || '',
    currency: user.currency || '',
    savings_goal: user.savingsGoal || '',
    financial_goal: user.financialGoal || '',
  });
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();

  useEffect(() => {
    if (!authUser) return;
    setForm({
      full_name: authUser.fullName || '',
      dob: authUser.dob || '',
      phone: authUser.phone || '',
      occupation: authUser.occupation || '',
      income: authUser.income || '',
      monthly_expenses: authUser.monthlyExpenses || '',
      currency: authUser.currency || '',
      savings_goal: authUser.savingsGoal || '',
      financial_goal: authUser.financialGoal || '',
    });
  }, [authUser]);

  useEffect(() => {
    document.title = 'Edit Details';
  }, []);

  const update = (field) => (e) => {
    setForm((prev) => ({ ...prev, [field]: e.target.value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    clearFlash();
    setSubmitting(true);
    try {
      const res = await postForm('/edit_details', form);
      if (res.status === 403) {
        setFlash({
          message: 'Save blocked (403 Forbidden): missing CSRF token from Spring Security backend.',
          category: 'danger',
        });
        return;
      }
      if (!res.ok || (res.url && res.url.includes('/edit_details'))) {
        setFlash({
          message: 'Please check your input and try again.',
          category: 'danger',
        });
        return;
      }
      await refreshAuth();
      setFlash({ message: 'Profile updated successfully!', category: 'success' });
      navigate('/settings');
    } catch {
      setFlash({
        message: 'Failed to update details. Please try again.',
        category: 'danger',
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <Navbar />

      <div className="page-wrap">
        <div className="container" role="main">
          <FlashAlert
            message={flash?.message}
            category={flash?.category}
            onClose={clearFlash}
          />
          <h2>Edit Your Details</h2>
          <form onSubmit={handleSubmit}>
            <div className="row g-3">
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="full_name">
                  Full Name
                </label>
                <input
                  className="form-control"
                  id="full_name"
                  type="text"
                  name="full_name"
                  autoComplete="name"
                  pattern="[A-Za-z ]+"
                  title="Letters and spaces only"
                  value={form.full_name}
                  onChange={update('full_name')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="dob">
                  Date of Birth
                </label>
                <input
                  className="form-control"
                  id="dob"
                  type="date"
                  name="dob"
                  autoComplete="bday"
                  value={form.dob}
                  onChange={update('dob')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="phone">
                  Phone
                </label>
                <input
                  className="form-control"
                  id="phone"
                  type="tel"
                  name="phone"
                  autoComplete="tel"
                  inputMode="numeric"
                  pattern="^\d{10,}$"
                  title="At least 10 digits"
                  value={form.phone}
                  onChange={update('phone')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="occupation">
                  Occupation
                </label>
                <input
                  className="form-control"
                  id="occupation"
                  type="text"
                  name="occupation"
                  autoComplete="organization-title"
                  value={form.occupation}
                  onChange={update('occupation')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="income">
                  Monthly Income
                </label>
                <input
                  className="form-control"
                  id="income"
                  type="number"
                  name="income"
                  min="0"
                  step="0.01"
                  value={form.income}
                  onChange={update('income')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="monthly_expenses">
                  Monthly Expenses (manual)
                </label>
                <input
                  className="form-control"
                  id="monthly_expenses"
                  type="number"
                  name="monthly_expenses"
                  min="0"
                  step="0.01"
                  value={form.monthly_expenses}
                  onChange={update('monthly_expenses')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="currency">
                  Preferred Currency
                </label>
                <input
                  className="form-control"
                  id="currency"
                  type="text"
                  name="currency"
                  list="currency-options"
                  value={form.currency}
                  onChange={update('currency')}
                />
                <datalist id="currency-options">
                  {CURRENCY_OPTIONS.map((opt) => (
                    <option key={opt} value={opt} />
                  ))}
                </datalist>
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="savings_goal">
                  Savings Goal
                </label>
                <input
                  className="form-control"
                  id="savings_goal"
                  type="number"
                  name="savings_goal"
                  min="0"
                  step="0.01"
                  value={form.savings_goal}
                  onChange={update('savings_goal')}
                />
              </div>
              <div className="col-12 col-md-6 col-xl-4">
                <label className="form-label" htmlFor="financial_goal">
                  Primary Financial Goal
                </label>
                <input
                  className="form-control"
                  id="financial_goal"
                  type="text"
                  name="financial_goal"
                  list="goal-options"
                  value={form.financial_goal}
                  onChange={update('financial_goal')}
                />
                <datalist id="goal-options">
                  {GOAL_OPTIONS.map((opt) => (
                    <option key={opt} value={opt} />
                  ))}
                </datalist>
              </div>
            </div>
            <div className="text-center mt-4">
              <button
                type="submit"
                className="btn btn-primary btn-compact px-5 py-2"
                disabled={submitting}
              >
                Save Changes
              </button>
            </div>
          </form>
        </div>
      </div>
    </>
  );
}
