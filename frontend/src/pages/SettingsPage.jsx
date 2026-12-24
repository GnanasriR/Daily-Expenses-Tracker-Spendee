import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import FlashAlert from '../components/FlashAlert';
import { useAuth } from '../context/AuthContext';

export default function SettingsPage() {
  const { user: authUser, flash, clearFlash } = useAuth();
  const user = authUser || {};

  useEffect(() => {
    document.title = 'User Profile Details';
  }, []);

  const display = (val) => (val !== null && val !== undefined && val !== '' ? val : 'Not set');

  return (
    <>
      <Navbar />
      <main className="profile-main">
        <div className="details-container fade-in hover-lift">
          <FlashAlert
            message={flash?.message}
            category={flash?.category}
            onClose={clearFlash}
          />
          <header className="page-header">
            <h2>User Profile</h2>
            <span className="date-badge">Your account details</span>
          </header>
          <div className="profile-grid">
            <div className="profile-grid__item">
              <div className="profile-grid__label">Full Name</div>
              <div className="profile-grid__value" id="fullName">{display(user.fullName)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Date of Birth</div>
              <div className="profile-grid__value" id="dob">{display(user.dob)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Email Address</div>
              <div className="profile-grid__value" id="email">{display(user.email)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Phone Number</div>
              <div className="profile-grid__value" id="phone">{display(user.phone)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Occupation</div>
              <div className="profile-grid__value" id="occupation">{display(user.occupation)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Monthly Income</div>
              <div className="profile-grid__value" id="income">{display(user.income)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Monthly Expenses</div>
              <div className="profile-grid__value" id="expenses">{display(user.monthlyExpenses)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Savings Goal</div>
              <div className="profile-grid__value" id="savingsGoal">{display(user.savingsGoal)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Preferred Currency</div>
              <div className="profile-grid__value" id="currency">{display(user.currency)}</div>
            </div>
            <div className="profile-grid__item">
              <div className="profile-grid__label">Financial Goal</div>
              <div className="profile-grid__value" id="financialGoal">{display(user.financialGoal)}</div>
            </div>
          </div>
          <div className="text-center">
            <Link className="btn btn-primary btn-edit" to="/edit_details">
              Edit Details
            </Link>
          </div>
        </div>
      </main>
    </>
  );
}
