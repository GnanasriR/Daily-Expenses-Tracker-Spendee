import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import Navbar from '../components/Navbar';
import FlashAlert from '../components/FlashAlert';
import { useAuth } from '../context/AuthContext';

export default function SettingsPage() {
  const { user: authUser, flash, clearFlash } = useAuth();
  const user = authUser || {};

  useEffect(() => {
    document.title = 'User Profile Details — FinBuddy';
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
          <table className="details-table">
            <tbody>
              <tr>
                <td>Full Name</td>
                <td id="fullName">{display(user.fullName)}</td>
              </tr>
              <tr>
                <td>Date of Birth</td>
                <td id="dob">{display(user.dob)}</td>
              </tr>
              <tr>
                <td>Email Address</td>
                <td id="email">{display(user.email)}</td>
              </tr>
              <tr>
                <td>Phone Number</td>
                <td id="phone">{display(user.phone)}</td>
              </tr>
              <tr>
                <td>Occupation</td>
                <td id="occupation">{display(user.occupation)}</td>
              </tr>
              <tr>
                <td>Monthly Income</td>
                <td id="income">{display(user.income)}</td>
              </tr>
              <tr>
                <td>Monthly Expenses</td>
                <td id="expenses">{display(user.monthlyExpenses)}</td>
              </tr>
              <tr>
                <td>Savings Goal</td>
                <td id="savingsGoal">{display(user.savingsGoal)}</td>
              </tr>
              <tr>
                <td>Preferred Currency</td>
                <td id="currency">{display(user.currency)}</td>
              </tr>
              <tr>
                <td>Financial Goal</td>
                <td id="financialGoal">{display(user.financialGoal)}</td>
              </tr>
            </tbody>
          </table>
          <Link className="btn btn-primary btn-edit" to="/edit_details">
            Edit Details
          </Link>
        </div>
      </main>
    </>
  );
}
