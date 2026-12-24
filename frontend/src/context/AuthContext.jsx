import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { apiFetch, fetchCsrfToken } from '../lib/api';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const [authChecked, setAuthChecked] = useState(false);
  const [user, setUser] = useState(null);
  const [currencySymbol, setCurrencySymbol] = useState('₹');
  const [unreadCount, setUnreadCount] = useState(0);
  const [flash, setFlash] = useState(null); // { message, category }

  const refreshAuth = useCallback(async () => {
    try {
      const me = await apiFetch('/api/auth/me');
      setUser(me);
      setIsAuthenticated(true);
      if (me?.currencySymbol) setCurrencySymbol(me.currencySymbol);
      try {
        const notifData = await apiFetch('/api/notifications');
        setUnreadCount(Number(notifData?.unreadCount || 0));
      } catch {
        setUnreadCount(0);
      }
      return true;
    } catch (err) {
      if (err?.status === 401) {
        setUser(null);
        setIsAuthenticated(false);
        setUnreadCount(0);
      }
      return false;
    } finally {
      setAuthChecked(true);
    }
  }, []);

  const refreshNotifications = useCallback(async () => {
    try {
      const data = await apiFetch('/api/notifications');
      setUnreadCount(Number(data?.unreadCount || 0));
      return data;
    } catch {
      return { notifications: [], unreadCount: 0 };
    }
  }, []);

  const clearFlash = useCallback(() => setFlash(null), []);

  useEffect(() => {
    fetchCsrfToken().finally(() => {
      refreshAuth();
    });
  }, [refreshAuth]);

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated,
        authChecked,
        currencySymbol,
        setCurrencySymbol,
        unreadCount,
        setUnreadCount,
        refreshAuth,
        refreshNotifications,
        flash,
        setFlash,
        clearFlash,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
