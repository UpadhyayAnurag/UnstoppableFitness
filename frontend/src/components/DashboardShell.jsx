import { useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import {
  Clock,
  CreditCard,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Menu,
  RefreshCw,
  Repeat,
  Tag,
  Users,
  X,
} from 'lucide-react';
import { roleMeta } from '../services/api';

const NAV_BY_ROLE = {
  SUPER_ADMIN: [
    { id: 'overview', label: 'Overview', icon: LayoutDashboard },
    { id: 'subscriptions', label: 'Subscriptions', icon: Repeat },
    { id: 'plans', label: 'Plans & Discounts', icon: Tag },
    { id: 'users', label: 'Users & Staff', icon: Users },
    { id: 'password-resets', label: 'Password Resets', icon: KeyRound },
    { id: 'payments', label: 'Payments & Late', icon: CreditCard },
  ],
  ADMIN: [
    { id: 'overview', label: 'Overview', icon: LayoutDashboard },
    { id: 'subscriptions', label: 'Subscriptions', icon: Repeat },
    { id: 'plans', label: 'Plans & Discounts', icon: Tag },
    { id: 'users', label: 'Clients & Ops', icon: Users },
    { id: 'payments', label: 'Payments & Late', icon: CreditCard },
  ],
  OPS: [
    { id: 'overview', label: 'Ops Desk', icon: LayoutDashboard },
    { id: 'subscriptions', label: 'Activate & Renew', icon: Repeat },
    { id: 'users', label: 'Clients', icon: Users },
    { id: 'plans', label: 'Active Plans', icon: Tag },
    { id: 'payments', label: 'Late Payments', icon: CreditCard },
  ],
};

function formatCountdown(ms) {
  const sec = Math.max(0, Math.floor(ms / 1000));
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  if (h > 0) {
    return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  }
  return `${m}:${String(s).padStart(2, '0')}`;
}

export function DashboardShell({
  user,
  expiresAt,
  activeTab,
  onTabChange,
  expirableCount,
  pendingResetCount = 0,
  onRefresh,
  refreshing,
  onLogout,
  children,
}) {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [remaining, setRemaining] = useState(() => (expiresAt ? expiresAt - Date.now() : null));
  const meta = roleMeta[user.role] || roleMeta.ADMIN;
  const navItems = NAV_BY_ROLE[user.role] || NAV_BY_ROLE.ADMIN;
  const initials = `${user.firstName?.[0] || ''}${user.lastName?.[0] || ''}`.toUpperCase() || 'U';
  const currentTitle = navItems.find((n) => n.id === activeTab)?.label || 'Dashboard';

  useEffect(() => {
    if (!expiresAt) {
      setRemaining(null);
      return;
    }
    setRemaining(expiresAt - Date.now());
    const id = setInterval(() => setRemaining(expiresAt - Date.now()), 1000);
    return () => clearInterval(id);
  }, [expiresAt]);

  return (
    <div
      className="app-shell"
      style={{ '--role-accent': meta.accent, '--role-soft': meta.soft }}
    >
      {sidebarOpen && (
        <div
          className="overlay"
          style={{ zIndex: 18, background: 'rgba(0,0,0,0.5)' }}
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside className={`sidebar ${sidebarOpen ? 'open' : ''}`}>
        <div className="sidebar-brand">
          <img className="brand-logo" src={`${import.meta.env.BASE_URL}logo.png`} alt="" />
          <div style={{ flex: 1 }}>
            <span className="brand-name" style={{ fontSize: 16 }}>Unstoppable Fitness</span>
            <span className="brand-sub">{meta.label} Console</span>
          </div>
          <button
            className="btn btn-ghost btn-sm mobile-menu-btn"
            onClick={() => setSidebarOpen(false)}
            aria-label="Close menu"
          >
            <X size={18} />
          </button>
        </div>

        <nav className="sidebar-nav">
          <div className="nav-section-label">Workspace</div>
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${active ? 'active' : ''}`}
                onClick={() => {
                  onTabChange(item.id);
                  setSidebarOpen(false);
                }}
              >
                {active && (
                  <motion.span
                    layoutId="sidebarActivePill"
                    className="nav-active-pill"
                    transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                  />
                )}
                <Icon size={18} />
                <span>{item.label}</span>
                {item.id === 'subscriptions' && expirableCount > 0 && (
                  <span className="nav-badge">{expirableCount}</span>
                )}
                {item.id === 'password-resets' && pendingResetCount > 0 && (
                  <span className="nav-badge">{pendingResetCount}</span>
                )}
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div className="user-card">
            <div className="avatar">{initials}</div>
            <div className="user-card-meta">
              <strong>{user.firstName} {user.lastName}</strong>
              <span>{user.email}</span>
            </div>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onLogout}>
            <LogOut size={15} />
            Sign out
          </button>
        </div>
      </aside>

      <div className="main-col">
        <header className="topbar">
          <div className="topbar-left">
            <button
              className="btn btn-secondary btn-sm mobile-menu-btn"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open menu"
            >
              <Menu size={18} />
            </button>
            <div>
              <h1 className="topbar-title">{currentTitle}</h1>
              <p className="topbar-sub">
                Signed in as {user.firstName} · <span className={`badge ${meta.badge}`} style={{ padding: '1px 7px', fontSize: 10.5 }}>{meta.label}</span>
              </p>
            </div>
          </div>

          <div className="topbar-right">
            <span className="status-pill live">
              <span className="live-dot" />
              Live API
            </span>
            {remaining !== null && (
              <span
                className={`status-pill timer ${remaining < 30000 ? 'low' : ''}`}
                title={`JWT session expires at ${new Date(expiresAt).toLocaleTimeString()}`}
              >
                <Clock size={12} />
                {formatCountdown(remaining)}
              </span>
            )}
            <button className="btn btn-secondary btn-sm" onClick={onRefresh} disabled={refreshing}>
              <RefreshCw size={14} style={{ transform: refreshing ? 'rotate(360deg)' : 'none', transition: 'transform 0.6s ease' }} />
              Refresh
            </button>
          </div>
        </header>

        <main className="page-content">
          {children}
        </main>
      </div>
    </div>
  );
}
