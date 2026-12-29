import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import FlashAlert from '../components/FlashAlert';
import { useAuth } from '../context/AuthContext';
import { CURRENCY_OPTIONS, GOAL_OPTIONS, postForm } from '../lib/api';

const INITIAL_FORM = {
  fullName: '',
  dob: '',
  email: '',
  phone: '',
  occupation: '',
  income: '',
  expenses: '',
  savingsGoal: '',
  currency: 'INR (₹)',
  financialGoal: 'Emergency Fund',
};

export default function UserDetailsPage() {
  const [form, setForm] = useState(INITIAL_FORM);
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();
  const { flash, setFlash, clearFlash, refreshAuth } = useAuth();

  useEffect(() => {
    document.title = 'User Details Form — FinBuddy';
  }, []);

  const update = (field) => (e) => {
    setForm((prev) => ({ ...prev, [field]: e.target.value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    clearFlash();
    setSubmitting(true);
    try {
      const res = await postForm('/userdetails', form);
      if (res.status === 403) {
        setFlash({
          message: 'Save blocked (403 Forbidden): missing CSRF token from Spring Security backend.',
          category: 'danger',
        });
        return;
      }
      if (!res.ok || (res.url && res.url.includes('/userdetails'))) {
        setFlash({
          message: 'Please check your details and try again.',
          category: 'danger',
        });
        return;
      }
      await refreshAuth();
      setFlash({ message: 'Details saved successfully!', category: 'success' });
      navigate('/index');
    } catch {
      setFlash({
        message: 'Failed to save details. Please try again.',
        category: 'danger',
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="userdetails-page">
      <div className="form-container" role="main">
        <FlashAlert
          message={flash?.message}
          category={flash?.category}
          onClose={clearFlash}
        />
        <h2>User Details</h2>
        <form id="userDetailsForm" onSubmit={handleSubmit}>
          <label htmlFor="fullName">Full Name</label>
          <input
            type="text"
            id="fullName"
            name="fullName"
            placeholder="Enter your name"
            autoComplete="name"
            required
            pattern="[A-Za-z ]+"
            title="Letters and spaces only"
            value={form.fullName}
            onChange={update('fullName')}
          />

          <label htmlFor="dob">Date of Birth</label>
          <input
            type="date"
            id="dob"
            name="dob"
            autoComplete="bday"
            required
            value={form.dob}
            onChange={update('dob')}
          />

          <label htmlFor="email">Email Address</label>
          <input
            type="email"
            id="email"
            name="email"
            placeholder="example@mail.com"
            autoComplete="email"
            autoCorrect="off"
            autoCapitalize="none"
            spellCheck={false}
            required
            pattern="^[^@\s]+@[^\d\s][^\s]*\.[^\s]+$"
            title="Must include @ and . and no digits after @"
            value={form.email}
            onChange={update('email')}
          />

          <label htmlFor="phone">Phone Number</label>
          <input
            type="tel"
            id="phone"
            name="phone"
            placeholder="Digits only"
            autoComplete="tel"
            inputMode="numeric"
            pattern="^\d{10,}$"
            title="At least 10 digits"
            value={form.phone}
            onChange={update('phone')}
          />

          <label htmlFor="occupation">Occupation</label>
          <input
            type="text"
            id="occupation"
            name="occupation"
            placeholder="e.g., Software Engineer"
            autoComplete="organization-title"
            value={form.occupation}
            onChange={update('occupation')}
          />

          <label htmlFor="income">Monthly Income</label>
          <input
            type="number"
            id="income"
            name="income"
            placeholder="e.g., 3000"
            min="0"
            step="0.01"
            value={form.income}
            onChange={update('income')}
          />

          <label htmlFor="expenses">Estimated Monthly Expenses</label>
          <input
            type="number"
            id="expenses"
            name="expenses"
            placeholder="e.g., 2000"
            min="0"
            step="0.01"
            value={form.expenses}
            onChange={update('expenses')}
          />

          <label htmlFor="savingsGoal">Savings Goal</label>
          <input
            type="number"
            id="savingsGoal"
            name="savingsGoal"
            placeholder="e.g., 10000"
            min="0"
            step="0.01"
            value={form.savingsGoal}
            onChange={update('savingsGoal')}
          />

          <label htmlFor="currency">Preferred Currency</label>
          <select
            id="currency"
            name="currency"
            value={form.currency}
            onChange={update('currency')}
          >
            {CURRENCY_OPTIONS.map((opt) => (
              <option key={opt} value={opt}>
                {opt}
              </option>
            ))}
          </select>

          <label htmlFor="financialGoal">Primary Financial Goal</label>
          <select
            id="financialGoal"
            name="financialGoal"
            value={form.financialGoal}
            onChange={update('financialGoal')}
          >
            {GOAL_OPTIONS.map((opt) => (
              <option key={opt} value={opt}>
                {opt}
              </option>
            ))}
          </select>

          <button type="submit" disabled={submitting}>
            Save Details
          </button>
        </form>
      </div>
    </div>
  );
}
