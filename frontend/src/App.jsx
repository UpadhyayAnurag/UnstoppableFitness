import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import { createApi, formatMoney } from './services/api';
import { LoginPage } from './components/LoginPage';
import { ChangePasswordScreen } from './components/ChangePasswordScreen';
import { DashboardShell } from './components/DashboardShell';
import { ClientRestrictedView, RoleOverview } from './components/RoleDashboards';
import { PlansSection } from './components/PlansSection';
import { SubscriptionsSection } from './components/SubscriptionsSection';
import { ClientsSection } from './components/ClientsSection';
import { PasswordResetsSection } from './components/PasswordResetsSection';
import { PaymentsSection } from './components/PaymentsSection';
import { Drawer, Modal } from './components/Modal';
import { ToastStack } from './components/Toast';

const todayISO = () => new Date().toISOString().slice(0, 10);
const addDaysISO = (isoDate, days) => {
  const [y, m, d] = isoDate.split('-').map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  dt.setUTCDate(dt.getUTCDate() + days);
  return dt.toISOString().slice(0, 10);
};
const addMonthsISO = (isoDate, months) => {
  const [y, m, d] = isoDate.split('-').map(Number);
  const dt = new Date(Date.UTC(y, m - 1 + months, d));
  if (dt.getUTCDate() !== d) {
    dt.setUTCDate(0);
  }
  return dt.toISOString().slice(0, 10);
};
const MAX_PAUSE_DAYS = 900;
const daysAgoISO = (n) => {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return d.toISOString().slice(0, 10);
};

const SESSION_KEY = 'pulsegym_session';
const TAB_KEY = 'pulsegym_tab';

function loadStoredSession() {
  try {
    const raw = localStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed?.token || !parsed?.user) {
      localStorage.removeItem(SESSION_KEY);
      return null;
    }
    if (typeof parsed.expiresAt === 'number' && parsed.expiresAt <= Date.now()) {
      localStorage.removeItem(SESSION_KEY);
      sessionStorage.removeItem(TAB_KEY);
      return null;
    }
    return parsed;
  } catch {
    localStorage.removeItem(SESSION_KEY);
    return null;
  }
}

function loadStoredTab() {
  try {
    return sessionStorage.getItem(TAB_KEY) || 'overview';
  } catch {
    return 'overview';
  }
}

export function App() {
  const [session, setSession] = useState(loadStoredSession); // { token, user, expiresAt }
  const [activeTab, setActiveTab] = useState(loadStoredTab);
  const [toasts, setToasts] = useState([]);

  // Server data
  const [plans, setPlans] = useState([]);
  const [users, setUsers] = useState([]);
  const [expirable, setExpirable] = useState([]);
  const [paused, setPaused] = useState([]);
  const [passwordResets, setPasswordResets] = useState([]);
  const [latePayments, setLatePayments] = useState([]);
  const [fromDate, setFromDate] = useState(daysAgoISO(120));
  const [toDate, setToDate] = useState(todayISO());
  const [refreshing, setRefreshing] = useState(false);

  // Modals & Drawers
  const [activateOpen, setActivateOpen] = useState(false);
  const [renewOpen, setRenewOpen] = useState(false);
  const [pauseOpen, setPauseOpen] = useState(false);
  const [createPlanOpen, setCreatePlanOpen] = useState(false);
  const [discountPlan, setDiscountPlan] = useState(null);
  const [createUserOpen, setCreateUserOpen] = useState(false);
  const [disableTarget, setDisableTarget] = useState(null);
  const [enableTarget, setEnableTarget] = useState(null);
  const [resetTarget, setResetTarget] = useState(null); // { mode: 'request' | 'user', id, name, email, role }
  const [tempPassword, setTempPassword] = useState('');
  const [historyClient, setHistoryClient] = useState(null);
  const [historyData, setHistoryData] = useState({ subs: [], payments: [], loading: false });

  // Form states
  const [activateForm, setActivateForm] = useState({ clientId: '', planId: '', startDate: todayISO(), method: 'UPI', reference: '' });
  const [renewForm, setRenewForm] = useState({ clientId: '', mode: 'repeat', planId: '', method: 'CASH', reference: '' });
  const [pauseForm, setPauseForm] = useState({ clientId: '', days: '7', locked: false });
  const [pauseSubInfo, setPauseSubInfo] = useState({ loading: false, sub: null, error: '' });
  const [planForm, setPlanForm] = useState({ name: '', description: '', price: '', durationMonths: '1' });
  const [discountForm, setDiscountForm] = useState({ effectivePrice: '', startDate: '', endDate: '' });
  const [userForm, setUserForm] = useState({ kind: 'client', email: '', password: '', firstName: '', lastName: '', phone: '', emergencyContact: '' });
  const [userImageFile, setUserImageFile] = useState(null);
  const [userImagePreview, setUserImagePreview] = useState(null);
  const [imageVersion, setImageVersion] = useState(0);
  const [submitting, setSubmitting] = useState(false);

  const toastId = useRef(0);
  const pushToast = useCallback((type, message) => {
    const id = ++toastId.current;
    setToasts((prev) => [...prev, { id, type, message }]);
    setTimeout(() => setToasts((prev) => prev.filter((t) => t.id !== id)), 3800);
  }, []);

  useEffect(() => {
    try {
      if (session) {
        localStorage.setItem(SESSION_KEY, JSON.stringify(session));
      } else {
        localStorage.removeItem(SESSION_KEY);
      }
    } catch {
      // ignore storage errors
    }
  }, [session]);

  useEffect(() => {
    try {
      if (session) {
        sessionStorage.setItem(TAB_KEY, activeTab);
      } else {
        sessionStorage.removeItem(TAB_KEY);
      }
    } catch {
      // ignore storage errors
    }
  }, [activeTab, session]);

  const handleLogout = useCallback((reason) => {
    try {
      localStorage.removeItem(SESSION_KEY);
      sessionStorage.removeItem(TAB_KEY);
    } catch {
      // ignore storage errors
    }
    setSession(null);
    setActiveTab('overview');
    setPlans([]);
    setUsers([]);
    setExpirable([]);
    setPaused([]);
    setPasswordResets([]);
    setLatePayments([]);
    if (reason) pushToast('info', reason);
  }, [pushToast]);

  const api = useMemo(() => {
    if (!session || session.user.mustChangePassword || session.user.role === 'CLIENT') return null;
    return createApi({
      token: session.token,
      onUnauthorized: () => handleLogout('Session expired — please sign in again.'),
    });
  }, [session, handleLogout]);

  const loadAll = useCallback(async (customFrom = fromDate, customTo = toDate) => {
    if (!api) return;
    setRefreshing(true);
    try {
      const promises = [
        api.listPlans(),
        api.listUsers(session.user.role === 'OPS' ? 'CLIENT' : undefined),
        api.listExpirable(),
        api.listPaused(),
        api.latePayments(customFrom, customTo),
      ];
      if (session.user.role === 'SUPER_ADMIN') {
        promises.push(api.listPasswordResetRequests());
      }
      const [p, u, ex, ps, late, resets] = await Promise.all(promises);
      setPlans(p || []);
      setUsers(u || []);
      setExpirable(ex || []);
      setPaused(ps || []);
      setLatePayments(late || []);
      setPasswordResets(resets || []);
    } catch (err) {
      pushToast('error', err.message || 'Failed to load dashboard data');
    } finally {
      setRefreshing(false);
    }
  }, [api, fromDate, toDate, session, pushToast]);

  useEffect(() => {
    if (api) loadAll();
  }, [api]); // eslint-disable-line react-hooks/exhaustive-deps

  const clients = useMemo(() => users.filter((u) => u.role === 'CLIENT'), [users]);
  const pendingResetCount = useMemo(
    () => passwordResets.filter((r) => r.status === 'PENDING').length,
    [passwordResets],
  );
  const canManagePlans = session?.user.role === 'SUPER_ADMIN' || session?.user.role === 'ADMIN';

  const openHistory = async (client) => {
    setHistoryClient(client);
    setHistoryData({ subs: [], payments: [], loading: true });
    try {
      const [subs, pays] = await Promise.all([
        api.clientSubscriptions(client.id),
        api.clientPayments(client.id, 0, 50),
      ]);
      setHistoryData({ subs: subs || [], payments: pays?.content || [], loading: false });
    } catch (err) {
      pushToast('error', err.message);
      setHistoryData({ subs: [], payments: [], loading: false });
    }
  };

  const handleActivate = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await api.activateSubscription({
        clientId: activateForm.clientId,
        planId: activateForm.planId,
        startDate: activateForm.startDate || null,
        payment: { method: activateForm.method, reference: activateForm.reference || activateForm.method },
      });
      pushToast('success', 'Subscription activated & payment recorded!');
      setActivateOpen(false);
      setActivateForm({ clientId: '', planId: '', startDate: todayISO(), method: 'UPI', reference: '' });
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleRenew = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const res = await api.renewSubscription({
        clientId: renewForm.clientId,
        planId: renewForm.mode === 'new' && renewForm.planId ? renewForm.planId : null,
        payment: { method: renewForm.method, reference: renewForm.reference || renewForm.method },
      });
      if (res?.status === 'SCHEDULED') {
        pushToast('success', `Payment recorded — upcoming plan scheduled to start on ${res.startDate}`);
      } else {
        pushToast('success', 'Renewal payment recorded & subscription is now active!');
      }
      setRenewOpen(false);
      setRenewForm({ clientId: '', mode: 'repeat', planId: '', method: 'CASH', reference: '' });
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleExpire = async (subId) => {
    try {
      await api.expireSubscription(subId);
      pushToast('success', 'Subscription marked as EXPIRED');
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    }
  };

  const loadActiveSubForPause = useCallback(async (clientId) => {
    if (!clientId) {
      setPauseSubInfo({ loading: false, sub: null, error: '' });
      return;
    }
    setPauseSubInfo({ loading: true, sub: null, error: '' });
    try {
      const subs = await api.clientSubscriptions(clientId);
      const activeSub = (subs || []).find((s) => s.status === 'ACTIVE') || null;
      if (!activeSub) {
        const pausedSub = (subs || []).find((s) => s.status === 'PAUSED');
        setPauseSubInfo({
          loading: false,
          sub: null,
          error: pausedSub
            ? `This client's subscription is already paused until ${pausedSub.pauseUntil}.`
            : 'No ACTIVE subscription found for this client.',
        });
      } else {
        setPauseSubInfo({ loading: false, sub: activeSub, error: '' });
      }
    } catch (err) {
      setPauseSubInfo({ loading: false, sub: null, error: err.message || 'Failed to load subscription.' });
    }
  }, [api]);

  const openPauseModal = useCallback(({ clientId = '', subscription = null } = {}) => {
    setPauseForm({ clientId: subscription ? subscription.clientId : clientId, days: '7', locked: Boolean(subscription) });
    if (subscription) {
      setPauseSubInfo({ loading: false, sub: subscription, error: '' });
    } else if (clientId) {
      loadActiveSubForPause(clientId);
    } else {
      setPauseSubInfo({ loading: false, sub: null, error: '' });
    }
    setPauseOpen(true);
  }, [loadActiveSubForPause]);

  const handlePause = async (e) => {
    e.preventDefault();
    const targetSub = pauseSubInfo.sub;
    const days = Number(pauseForm.days);
    if (!targetSub) {
      pushToast('error', 'Select a client with an active subscription first.');
      return;
    }
    if (!Number.isInteger(days) || days < 1 || days > MAX_PAUSE_DAYS) {
      pushToast('error', `Pause days must be a whole number between 1 and ${MAX_PAUSE_DAYS}.`);
      return;
    }
    setSubmitting(true);
    try {
      const updated = await api.pauseSubscription(targetSub.id, days);
      pushToast('success', `Subscription paused until ${updated.pauseUntil}. New end date: ${updated.endDate}.`);
      setPauseOpen(false);
      setPauseForm({ clientId: '', days: '7', locked: false });
      setPauseSubInfo({ loading: false, sub: null, error: '' });
      await loadAll();
      if (historyClient && historyClient.id === updated.clientId) {
        await openHistory(historyClient);
      }
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleCreatePlan = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await api.createPlan({
        name: planForm.name,
        description: planForm.description,
        price: Number(planForm.price),
        durationMonths: Number(planForm.durationMonths),
      });
      pushToast('success', `Plan "${planForm.name}" created!`);
      setCreatePlanOpen(false);
      setPlanForm({ name: '', description: '', price: '', durationMonths: '1' });
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveDiscount = async (e) => {
    e.preventDefault();
    if (!discountPlan) return;
    const actualPrice = Number(discountPlan.price);
    const effectiveVal = Number(discountForm.effectivePrice);
    if (Number.isNaN(effectiveVal) || effectiveVal < 0 || effectiveVal > actualPrice) {
      pushToast('error', `Effective price must be between ${formatMoney(0)} and ${formatMoney(actualPrice)}`);
      return;
    }
    setSubmitting(true);
    try {
      const updated = await api.setDiscount(discountPlan.id, {
        effectivePrice: effectiveVal,
        startDate: discountForm.startDate || null,
        endDate: discountForm.endDate || null,
      });
      pushToast('success', `Discount saved (${Number(updated.discountPercent).toFixed(2)}% off) for "${discountPlan.name}"`);
      setDiscountPlan(null);
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleRetirePlan = async (plan) => {
    try {
      await api.retirePlan(plan.id);
      pushToast('info', `Plan "${plan.name}" retired`);
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    }
  };

  const resetCreateUserImage = useCallback(() => {
    setUserImagePreview((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return null;
    });
    setUserImageFile(null);
  }, []);

  const handleSelectUserImage = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const allowed = ['image/jpeg', 'image/png', 'image/jpg'];
    if (!allowed.includes(file.type)) {
      pushToast('error', 'Only JPEG and PNG images are supported.');
      e.target.value = '';
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      pushToast('error', 'Image must be 5 MB or smaller.');
      e.target.value = '';
      return;
    }
    setUserImagePreview((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return URL.createObjectURL(file);
    });
    setUserImageFile(file);
  };

  const handleCreateUser = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const base = {
        email: userForm.email,
        password: userForm.password,
        firstName: userForm.firstName,
        lastName: userForm.lastName,
        phone: userForm.phone,
      };
      const payload = userForm.kind === 'client' ? { ...base, emergencyContact: userForm.emergencyContact } : base;
      const created = await api.createUser(userForm.kind, payload);
      if (userImageFile && created?.id) {
        try {
          await api.uploadUserImage(created.id, userImageFile);
          setImageVersion((v) => v + 1);
          pushToast('success', `${userForm.kind.toUpperCase()} account & photo created!`);
        } catch (imgErr) {
          pushToast('error', `Account created, but image upload failed: ${imgErr.message}`);
        }
      } else {
        pushToast('success', `${userForm.kind.toUpperCase()} account created!`);
      }
      setCreateUserOpen(false);
      setUserForm({ kind: 'client', email: '', password: '', firstName: '', lastName: '', phone: '', emergencyContact: '' });
      resetCreateUserImage();
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleDisableUser = async () => {
    if (!disableTarget) return;
    setSubmitting(true);
    try {
      await api.disableUser(disableTarget.id);
      pushToast('success', `${disableTarget.firstName} ${disableTarget.lastName} has been disabled`);
      setDisableTarget(null);
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleEnableUser = async () => {
    if (!enableTarget) return;
    setSubmitting(true);
    try {
      await api.enableUser(enableTarget.id);
      pushToast('success', `${enableTarget.firstName} ${enableTarget.lastName} has been enabled`);
      setEnableTarget(null);
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const generateTempPassword = () => {
    const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789';
    const bytes = new Uint8Array(12);
    crypto.getRandomValues(bytes);
    const value = Array.from(bytes, (b) => alphabet[b % alphabet.length]).join('');
    setTempPassword(value);
  };

  const handleConfirmResetPassword = async (e) => {
    e.preventDefault();
    if (!resetTarget) return;
    if (tempPassword.length < 8) {
      pushToast('error', 'Temporary password must be at least 8 characters.');
      return;
    }
    setSubmitting(true);
    try {
      if (resetTarget.mode === 'request') {
        await api.resolvePasswordResetRequest(resetTarget.id, tempPassword);
      } else {
        await api.resetUserPassword(resetTarget.id, tempPassword);
      }
      pushToast('success', `Password reset for ${resetTarget.name}. They must set a new password on next login.`);
      setResetTarget(null);
      setTempPassword('');
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleRejectResetRequest = async (req) => {
    try {
      await api.rejectPasswordResetRequest(req.id);
      pushToast('info', `Rejected reset request for ${req.userName}`);
      await loadAll();
    } catch (err) {
      pushToast('error', err.message);
    }
  };

  const handleDateRange = (newFrom, newTo) => {
    setFromDate(newFrom);
    setToDate(newTo);
    loadAll(newFrom, newTo);
  };

  if (!session) {
    return (
      <>
        <LoginPage
          onAuthenticated={(s) => {
            setSession(s);
            setActiveTab('overview');
          }}
          onToast={pushToast}
        />
        <ToastStack toasts={toasts} />
      </>
    );
  }

  if (session.user.mustChangePassword) {
    return (
      <>
        <ChangePasswordScreen
          session={session}
          onPasswordChanged={(updatedUser) => setSession((prev) => (prev ? { ...prev, user: updatedUser } : prev))}
          onLogout={() => handleLogout('Signed out')}
          onUnauthorized={() => handleLogout('Session expired — please sign in again.')}
          onToast={pushToast}
        />
        <ToastStack toasts={toasts} />
      </>
    );
  }

  if (session.user.role === 'CLIENT') {
    return (
      <>
        <ClientRestrictedView user={session.user} onLogout={() => handleLogout('Signed out')} />
        <ToastStack toasts={toasts} />
      </>
    );
  }

  return (
    <>
      <DashboardShell
        user={session.user}
        expiresAt={session.expiresAt}
        activeTab={activeTab}
        onTabChange={setActiveTab}
        expirableCount={expirable.length}
        pendingResetCount={pendingResetCount}
        onRefresh={() => loadAll()}
        refreshing={refreshing}
        onLogout={() => handleLogout('Signed out successfully')}
      >
        <AnimatePresence mode="wait">
          <motion.div
            key={activeTab}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -6 }}
            transition={{ duration: 0.2, ease: [0.22, 1, 0.36, 1] }}
          >
            {activeTab === 'overview' && (
              <RoleOverview
                user={session.user}
                plans={plans}
                users={users}
                expirable={expirable}
                latePayments={latePayments}
                onNavigate={setActiveTab}
                onOpenActivate={() => setActivateOpen(true)}
                onOpenRenew={() => setRenewOpen(true)}
                onOpenCreatePlan={() => setCreatePlanOpen(true)}
                onOpenCreateUser={() => setCreateUserOpen(true)}
                onExpire={handleExpire}
              />
            )}
            {activeTab === 'subscriptions' && (
              <SubscriptionsSection
                expirable={expirable}
                paused={paused}
                onOpenActivate={() => setActivateOpen(true)}
                onOpenRenew={() => setRenewOpen(true)}
                onOpenPause={() => openPauseModal()}
                onExpire={handleExpire}
                onViewClient={openHistory}
              />
            )}
            {activeTab === 'plans' && (
              <PlansSection
                plans={plans}
                canManage={canManagePlans}
                onOpenCreate={() => setCreatePlanOpen(true)}
                onOpenDiscount={(p) => {
                  setDiscountPlan(p);
                  setDiscountForm({
                    effectivePrice: String(p.effectivePrice ?? p.price),
                    startDate: p.discountStart || '',
                    endDate: p.discountEnd || '',
                  });
                }}
                onRetire={handleRetirePlan}
              />
            )}
            {activeTab === 'users' && (
              <ClientsSection
                api={api}
                currentRole={session.user.role}
                currentUserId={session.user.id}
                users={users}
                imageVersion={imageVersion}
                onOpenCreateUser={() => setCreateUserOpen(true)}
                onOpenHistory={openHistory}
                onQuickActivate={(id) => {
                  setActivateForm((f) => ({ ...f, clientId: id }));
                  setActivateOpen(true);
                }}
                onQuickRenew={(id) => {
                  setRenewForm((f) => ({ ...f, clientId: id }));
                  setRenewOpen(true);
                }}
                onQuickPause={(id) => openPauseModal({ clientId: id })}
                onRequestDisable={setDisableTarget}
                onRequestEnable={setEnableTarget}
                onRequestResetPassword={(u) => {
                  setResetTarget({
                    mode: 'user',
                    id: u.id,
                    name: `${u.firstName} ${u.lastName}`,
                    email: u.email,
                    role: u.role,
                  });
                  setTempPassword('');
                }}
              />
            )}
            {activeTab === 'password-resets' && session.user.role === 'SUPER_ADMIN' && (
              <PasswordResetsSection
                requests={passwordResets}
                onOpenResolve={(r) => {
                  setResetTarget({
                    mode: 'request',
                    id: r.id,
                    name: r.userName,
                    email: r.userEmail,
                    role: r.userRole,
                  });
                  setTempPassword('');
                }}
                onReject={handleRejectResetRequest}
              />
            )}
            {activeTab === 'payments' && (
              <PaymentsSection
                latePayments={latePayments}
                fromDate={fromDate}
                toDate={toDate}
                onChangeRange={handleDateRange}
                clients={clients}
                onLoadClientPayments={(id) => api.clientPayments(id, 0, 50)}
              />
            )}
          </motion.div>
        </AnimatePresence>
      </DashboardShell>

      {/* Activate Subscription Modal */}
      <Modal
        open={activateOpen}
        onClose={() => setActivateOpen(false)}
        title="Activate Subscription"
        subtitle="Select a start date (today or past) and record a PAID payment"
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setActivateOpen(false)}>Cancel</button>
            <button className="btn btn-primary" form="activateForm" type="submit" disabled={submitting}>
              {submitting ? 'Activating…' : 'Activate & Record Payment'}
            </button>
          </>
        }
      >
        <form id="activateForm" onSubmit={handleActivate}>
          <div className="field">
            <label>Client</label>
            <select
              className="select"
              required
              value={activateForm.clientId}
              onChange={(e) => setActivateForm({ ...activateForm, clientId: e.target.value })}
            >
              <option value="">Select client…</option>
              {clients.map((c) => (
                <option key={c.id} value={c.id}>{c.firstName} {c.lastName} ({c.email})</option>
              ))}
            </select>
          </div>
          <div className="form-row">
            <div className="field">
              <label>Plan</label>
              <select
                className="select"
                required
                value={activateForm.planId}
                onChange={(e) => setActivateForm({ ...activateForm, planId: e.target.value })}
              >
                <option value="">Select plan…</option>
                {plans.map((p) => (
                  <option key={p.id} value={p.id}>{p.name} — {formatMoney(p.effectivePrice)} ({p.durationMonths} mo)</option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="activate-start-date">Subscription Start Date</label>
              <input
                id="activate-start-date"
                className="input"
                type="date"
                required
                max={todayISO()}
                value={activateForm.startDate}
                onChange={(e) => setActivateForm({ ...activateForm, startDate: e.target.value })}
              />
            </div>
          </div>
          {(() => {
            const selectedPlan = plans.find((p) => p.id === activateForm.planId);
            if (!selectedPlan || !activateForm.startDate) return null;
            const endDate = addMonthsISO(activateForm.startDate, selectedPlan.durationMonths);
            const isPastEnd = endDate < todayISO();
            return (
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  padding: '10px 13px',
                  borderRadius: 11,
                  background: isPastEnd ? 'var(--warning-soft)' : 'var(--surface-subtle)',
                  border: `1px solid ${isPastEnd ? '#fde68a' : 'var(--border)'}`,
                  fontSize: 12.5,
                  marginBottom: 14,
                }}
              >
                <span>
                  Period: <strong>{activateForm.startDate} → {endDate}</strong>
                </span>
                <span className={`badge ${isPastEnd ? 'badge-overdue' : 'badge-active'}`}>
                  {isPastEnd ? 'Overdue on activation' : 'Current'}
                </span>
              </div>
            );
          })()}
          <div className="form-row">
            <div className="field">
              <label>Payment Method</label>
              <select
                className="select"
                value={activateForm.method}
                onChange={(e) => setActivateForm({ ...activateForm, method: e.target.value })}
              >
                <option value="UPI">UPI</option>
                <option value="CASH">CASH</option>
                <option value="CARD">CARD</option>
                <option value="BANK_TRANSFER">BANK_TRANSFER</option>
              </select>
            </div>
            <div className="field">
              <label>Reference / Txn ID</label>
              <input
                className="input"
                placeholder="e.g. UPI-12345"
                value={activateForm.reference}
                onChange={(e) => setActivateForm({ ...activateForm, reference: e.target.value })}
              />
            </div>
          </div>
        </form>
      </Modal>

      {/* Renew / Record Payment Modal */}
      <Modal
        open={renewOpen}
        onClose={() => setRenewOpen(false)}
        title="Renew / Record Fee Payment"
        subtitle="Repeat the client's last plan or switch to a new active plan"
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setRenewOpen(false)}>Cancel</button>
            <button className="btn btn-success" form="renewForm" type="submit" disabled={submitting}>
              {submitting ? 'Saving…' : 'Confirm Payment'}
            </button>
          </>
        }
      >
        <form id="renewForm" onSubmit={handleRenew}>
          <div className="field">
            <label>Client</label>
            <select
              className="select"
              required
              value={renewForm.clientId}
              onChange={(e) => setRenewForm({ ...renewForm, clientId: e.target.value })}
            >
              <option value="">Select client…</option>
              {clients.map((c) => (
                <option key={c.id} value={c.id}>{c.firstName} {c.lastName} ({c.email})</option>
              ))}
            </select>
          </div>

          <div className="field">
            <label>Plan Option</label>
            <div className="tabs" style={{ width: '100%' }}>
              <button
                type="button"
                className={`tab-btn ${renewForm.mode === 'repeat' ? 'active' : ''}`}
                style={{ flex: 1 }}
                onClick={() => setRenewForm({ ...renewForm, mode: 'repeat', planId: '' })}
              >
                {renewForm.mode === 'repeat' && <motion.span layoutId="renewModePill" className="tab-indicator" />}
                Repeat Last Plan
              </button>
              <button
                type="button"
                className={`tab-btn ${renewForm.mode === 'new' ? 'active' : ''}`}
                style={{ flex: 1 }}
                onClick={() => setRenewForm({ ...renewForm, mode: 'new' })}
              >
                {renewForm.mode === 'new' && <motion.span layoutId="renewModePill" className="tab-indicator" />}
                Select New Plan
              </button>
            </div>
          </div>

          {renewForm.mode === 'new' && (
            <div className="field">
              <label>New Plan</label>
              <select
                className="select"
                required
                value={renewForm.planId}
                onChange={(e) => setRenewForm({ ...renewForm, planId: e.target.value })}
              >
                <option value="">Choose plan…</option>
                {plans.map((p) => (
                  <option key={p.id} value={p.id}>{p.name} — {formatMoney(p.effectivePrice)} ({p.durationMonths} mo)</option>
                ))}
              </select>
            </div>
          )}

          <div className="form-row">
            <div className="field">
              <label>Payment Method</label>
              <select
                className="select"
                value={renewForm.method}
                onChange={(e) => setRenewForm({ ...renewForm, method: e.target.value })}
              >
                <option value="CASH">CASH</option>
                <option value="UPI">UPI</option>
                <option value="CARD">CARD</option>
                <option value="BANK_TRANSFER">BANK_TRANSFER</option>
              </select>
            </div>
            <div className="field">
              <label>Reference / Txn ID</label>
              <input
                className="input"
                placeholder="e.g. CASH or UPI ref"
                value={renewForm.reference}
                onChange={(e) => setRenewForm({ ...renewForm, reference: e.target.value })}
              />
            </div>
          </div>
        </form>
      </Modal>

      {/* Pause Membership Modal */}
      <Modal
        open={pauseOpen}
        onClose={() => setPauseOpen(false)}
        title="Pause Membership"
        subtitle={`Postpone subscription end date by up to ${MAX_PAUSE_DAYS} days`}
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setPauseOpen(false)}>Cancel</button>
            <button
              className="btn btn-primary"
              form="pauseForm"
              type="submit"
              disabled={
                submitting ||
                pauseSubInfo.loading ||
                !pauseSubInfo.sub ||
                !Number.isInteger(Number(pauseForm.days)) ||
                Number(pauseForm.days) < 1 ||
                Number(pauseForm.days) > MAX_PAUSE_DAYS
              }
            >
              {submitting ? 'Pausing…' : 'Pause Membership'}
            </button>
          </>
        }
      >
        <form id="pauseForm" onSubmit={handlePause}>
          <div className="field">
            <label>Client</label>
            <select
              className="select"
              required
              disabled={pauseForm.locked}
              value={pauseForm.clientId}
              onChange={(e) => {
                const nextId = e.target.value;
                setPauseForm((f) => ({ ...f, clientId: nextId }));
                loadActiveSubForPause(nextId);
              }}
            >
              <option value="">Select client…</option>
              {clients.map((c) => (
                <option key={c.id} value={c.id}>{c.firstName} {c.lastName} ({c.email})</option>
              ))}
            </select>
          </div>

          {pauseSubInfo.loading && (
            <div className="cell-sub" style={{ marginBottom: 14 }}>Checking active subscription…</div>
          )}

          {pauseSubInfo.error && (
            <div className="error-banner">{pauseSubInfo.error}</div>
          )}

          {pauseSubInfo.sub && (
            <div
              style={{
                padding: '11px 14px',
                borderRadius: 12,
                background: 'var(--surface-subtle)',
                border: '1px solid var(--border)',
                marginBottom: 16,
                fontSize: 13,
              }}
            >
              <div><strong>Plan:</strong> {pauseSubInfo.sub.planName}</div>
              <div><strong>Current Period:</strong> {pauseSubInfo.sub.startDate} → {pauseSubInfo.sub.endDate}</div>
            </div>
          )}

          <div className="field">
            <label>Number of Days to Pause (max {MAX_PAUSE_DAYS})</label>
            <input
              className="input"
              type="number"
              min="1"
              max={MAX_PAUSE_DAYS}
              step="1"
              required
              value={pauseForm.days}
              onChange={(e) => setPauseForm((f) => ({ ...f, days: e.target.value }))}
            />
            <span className="cell-sub" style={{ marginTop: 4 }}>
              Sets status to PAUSED for this period and pushes the end date forward. Any scheduled renewals shift automatically.
            </span>
          </div>

          {(() => {
            const parsed = Number(pauseForm.days);
            const hasInput = pauseForm.days !== '';
            const invalid = hasInput && (!Number.isInteger(parsed) || parsed < 1 || parsed > MAX_PAUSE_DAYS);
            if (invalid) {
              return (
                <div className="error-banner">
                  Enter a whole number of days between 1 and {MAX_PAUSE_DAYS}.
                </div>
              );
            }
            if (!pauseSubInfo.sub || !hasInput) return null;
            const today = todayISO();
            const resumeDate = addDaysISO(today, parsed);
            const newEndDate = addDaysISO(pauseSubInfo.sub.endDate, parsed);
            return (
              <div
                style={{
                  display: 'grid',
                  gridTemplateColumns: '1fr 1fr',
                  gap: 10,
                  padding: '12px 14px',
                  borderRadius: 12,
                  background: 'var(--warning-soft)',
                  border: '1px solid #fde68a',
                  fontSize: 13,
                }}
              >
                <div>
                  <span className="cell-sub" style={{ color: 'var(--warning)' }}>Paused Period</span>
                  <strong style={{ display: 'block', color: 'var(--ink)' }}>{today} → {resumeDate}</strong>
                </div>
                <div style={{ textAlign: 'right' }}>
                  <span className="cell-sub" style={{ color: 'var(--warning)' }}>New Expiry Date</span>
                  <strong style={{ display: 'block', color: 'var(--ink)' }}>{newEndDate}</strong>
                </div>
              </div>
            );
          })()}
        </form>
      </Modal>

      {/* Create Plan Modal */}
      <Modal
        open={createPlanOpen}
        onClose={() => setCreatePlanOpen(false)}
        title="Create Membership Plan"
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setCreatePlanOpen(false)}>Cancel</button>
            <button className="btn btn-primary" form="planForm" type="submit" disabled={submitting}>
              {submitting ? 'Creating…' : 'Create Plan'}
            </button>
          </>
        }
      >
        <form id="planForm" onSubmit={handleCreatePlan}>
          <div className="field">
            <label>Plan Name</label>
            <input className="input" required placeholder="e.g. Monthly Pro" value={planForm.name} onChange={(e) => setPlanForm({ ...planForm, name: e.target.value })} />
          </div>
          <div className="field">
            <label>Description</label>
            <textarea className="textarea" rows={2} placeholder="Included perks and access…" value={planForm.description} onChange={(e) => setPlanForm({ ...planForm, description: e.target.value })} />
          </div>
          <div className="form-row">
            <div className="field">
              <label>Price (INR)</label>
              <input className="input" type="number" step="0.01" min="0.01" required value={planForm.price} onChange={(e) => setPlanForm({ ...planForm, price: e.target.value })} />
            </div>
            <div className="field">
              <label>Duration (Months)</label>
              <input className="input" type="number" min="1" required value={planForm.durationMonths} onChange={(e) => setPlanForm({ ...planForm, durationMonths: e.target.value })} />
            </div>
          </div>
        </form>
      </Modal>

      {/* Discount Modal (Reverse Percentage Calculation) */}
      <Modal
        open={Boolean(discountPlan)}
        onClose={() => setDiscountPlan(null)}
        title={`Discount — ${discountPlan?.name || ''}`}
        subtitle="Enter the effective price; discount % is calculated automatically."
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setDiscountPlan(null)}>Cancel</button>
            <button
              className="btn btn-primary"
              form="discountForm"
              type="submit"
              disabled={
                submitting ||
                !discountPlan ||
                discountForm.effectivePrice === '' ||
                Number(discountForm.effectivePrice) < 0 ||
                Number(discountForm.effectivePrice) > Number(discountPlan.price)
              }
            >
              {submitting ? 'Saving…' : 'Save Discount'}
            </button>
          </>
        }
      >
        <form id="discountForm" onSubmit={handleSaveDiscount}>
          {(() => {
            const actual = Number(discountPlan?.price || 0);
            const hasInput = discountForm.effectivePrice !== '';
            const eff = Number(discountForm.effectivePrice);
            const invalid = hasInput && (Number.isNaN(eff) || eff < 0 || eff > actual);
            const diff = !invalid && hasInput && actual > 0 ? actual - eff : 0;
            const pct = !invalid && hasInput && actual > 0 ? (diff / actual) * 100 : 0;
            return (
              <>
                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    padding: '11px 14px',
                    borderRadius: 12,
                    background: 'var(--surface-subtle)',
                    border: '1px solid var(--border)',
                    marginBottom: 16,
                  }}
                >
                  <span className="cell-sub" style={{ fontWeight: 600 }}>Actual Plan Price</span>
                  <strong style={{ fontSize: 16 }}>{formatMoney(actual)}</strong>
                </div>

                <div className="field">
                  <label>Effective Price (INR)</label>
                  <input
                    className="input"
                    type="number"
                    step="0.01"
                    min="0"
                    max={actual || undefined}
                    required
                    placeholder={`Enter price up to ${actual}`}
                    value={discountForm.effectivePrice}
                    onChange={(e) => setDiscountForm({ ...discountForm, effectivePrice: e.target.value })}
                  />
                  <span className="cell-sub" style={{ marginTop: 4 }}>
                    Enter {formatMoney(actual)} to remove the discount.
                  </span>
                </div>

                {invalid ? (
                  <div className="error-banner" style={{ marginBottom: 16 }}>
                    Effective price must be between {formatMoney(0)} and {formatMoney(actual)}.
                  </div>
                ) : (
                  <div
                    style={{
                      display: 'grid',
                      gridTemplateColumns: '1fr 1fr',
                      gap: 10,
                      padding: '12px 14px',
                      borderRadius: 12,
                      background: pct > 0 ? 'var(--success-soft)' : 'var(--surface-subtle)',
                      border: `1px solid ${pct > 0 ? '#a7f3d0' : 'var(--border)'}`,
                      marginBottom: 16,
                    }}
                  >
                    <div>
                      <span className="cell-sub">Discount Amount</span>
                      <strong style={{ display: 'block', fontSize: 15, color: pct > 0 ? 'var(--success)' : 'var(--ink)' }}>
                        {formatMoney(diff)}
                      </strong>
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <span className="cell-sub">Calculated Discount</span>
                      <strong style={{ display: 'block', fontSize: 15, color: pct > 0 ? 'var(--success)' : 'var(--ink)' }}>
                        {pct.toFixed(2)}% OFF
                      </strong>
                    </div>
                  </div>
                )}
              </>
            );
          })()}

          <div className="form-row">
            <div className="field">
              <label>Start Date (optional)</label>
              <input className="input" type="date" value={discountForm.startDate} onChange={(e) => setDiscountForm({ ...discountForm, startDate: e.target.value })} />
            </div>
            <div className="field">
              <label>End Date (optional)</label>
              <input className="input" type="date" value={discountForm.endDate} onChange={(e) => setDiscountForm({ ...discountForm, endDate: e.target.value })} />
            </div>
          </div>
        </form>
      </Modal>

      {/* Create User Modal */}
      <Modal
        open={createUserOpen}
        onClose={() => {
          setCreateUserOpen(false);
          resetCreateUserImage();
        }}
        title="Create Account"
        subtitle="Available account types depend on your role"
        footer={
          <>
            <button
              className="btn btn-secondary"
              onClick={() => {
                setCreateUserOpen(false);
                resetCreateUserImage();
              }}
            >
              Cancel
            </button>
            <button className="btn btn-primary" form="userForm" type="submit" disabled={submitting}>
              {submitting ? 'Creating…' : 'Create User'}
            </button>
          </>
        }
      >
        <form id="userForm" onSubmit={handleCreateUser}>
          <div className="field">
            <label htmlFor="user-image">Profile Photo (optional · JPEG or PNG, max 5 MB)</label>
            <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
              <div
                style={{
                  width: 64,
                  height: 64,
                  borderRadius: 14,
                  overflow: 'hidden',
                  border: '1px solid var(--border)',
                  background: 'var(--surface-subtle)',
                  display: 'grid',
                  placeItems: 'center',
                  flexShrink: 0,
                  fontSize: 11,
                  color: 'var(--ink-3)',
                }}
              >
                {userImagePreview ? (
                  <img
                    src={userImagePreview}
                    alt="Selected preview"
                    style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }}
                  />
                ) : (
                  'No photo'
                )}
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 6, flex: 1 }}>
                <input
                  id="user-image"
                  type="file"
                  accept="image/jpeg,image/png"
                  onChange={handleSelectUserImage}
                  style={{ fontSize: 13 }}
                />
                {userImageFile && (
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <span className="cell-sub" style={{ margin: 0 }}>{userImageFile.name}</span>
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      style={{ padding: '2px 6px', fontSize: 11.5 }}
                      onClick={resetCreateUserImage}
                    >
                      Remove
                    </button>
                  </div>
                )}
              </div>
            </div>
          </div>
          <div className="field">
            <label>Account Role</label>
            <select className="select" value={userForm.kind} onChange={(e) => setUserForm({ ...userForm, kind: e.target.value })}>
              <option value="client">Client</option>
              {(session.user.role === 'SUPER_ADMIN' || session.user.role === 'ADMIN') && (
                <option value="ops">Ops Staff</option>
              )}
              {session.user.role === 'SUPER_ADMIN' && (
                <option value="admin">Admin</option>
              )}
            </select>
          </div>
          <div className="form-row">
            <div className="field">
              <label>First Name</label>
              <input className="input" required value={userForm.firstName} onChange={(e) => setUserForm({ ...userForm, firstName: e.target.value })} />
            </div>
            <div className="field">
              <label>Last Name</label>
              <input className="input" required value={userForm.lastName} onChange={(e) => setUserForm({ ...userForm, lastName: e.target.value })} />
            </div>
          </div>
          <div className="field">
            <label>Email</label>
            <input className="input" type="email" required value={userForm.email} onChange={(e) => setUserForm({ ...userForm, email: e.target.value })} />
          </div>
          <div className="form-row">
            <div className="field">
              <label>Phone (with country code)</label>
              <input className="input" required placeholder="919876543210" value={userForm.phone} onChange={(e) => setUserForm({ ...userForm, phone: e.target.value })} />
            </div>
            <div className="field">
              <label>Password</label>
              <input className="input" type="password" required minLength={8} value={userForm.password} onChange={(e) => setUserForm({ ...userForm, password: e.target.value })} />
            </div>
          </div>
          {userForm.kind === 'client' && (
            <div className="field">
              <label>Emergency Contact</label>
              <input className="input" placeholder="919876543211" value={userForm.emergencyContact} onChange={(e) => setUserForm({ ...userForm, emergencyContact: e.target.value })} />
            </div>
          )}
        </form>
      </Modal>

      {/* Disable User Confirmation Modal */}
      <Modal
        open={Boolean(disableTarget)}
        onClose={() => setDisableTarget(null)}
        title="Disable User Account"
        subtitle="The user will no longer be able to sign in."
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setDisableTarget(null)}>Cancel</button>
            <button className="btn btn-danger" onClick={handleDisableUser} disabled={submitting}>
              {submitting ? 'Disabling…' : 'Confirm Disable'}
            </button>
          </>
        }
      >
        {disableTarget && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <p style={{ margin: 0, fontSize: 14, color: 'var(--ink-2)' }}>
              Are you sure you want to disable{' '}
              <strong style={{ color: 'var(--ink)' }}>
                {disableTarget.firstName} {disableTarget.lastName}
              </strong>
              ? Their historical subscriptions and payment records will remain intact.
            </p>
            <div
              style={{
                padding: '11px 14px',
                borderRadius: 12,
                background: 'var(--surface-subtle)',
                border: '1px solid var(--border)',
                fontSize: 13,
              }}
            >
              <div><strong>Email:</strong> {disableTarget.email}</div>
              <div><strong>Role:</strong> {disableTarget.role}</div>
              <div className="mono" style={{ color: 'var(--ink-3)', marginTop: 4 }}>{disableTarget.id}</div>
            </div>
          </div>
        )}
      </Modal>

      {/* Enable User Confirmation Modal */}
      <Modal
        open={Boolean(enableTarget)}
        onClose={() => setEnableTarget(null)}
        title="Enable User Account"
        subtitle="The user will regain access to sign in."
        footer={
          <>
            <button className="btn btn-secondary" onClick={() => setEnableTarget(null)}>Cancel</button>
            <button className="btn btn-success" onClick={handleEnableUser} disabled={submitting}>
              {submitting ? 'Enabling…' : 'Confirm Enable'}
            </button>
          </>
        }
      >
        {enableTarget && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <p style={{ margin: 0, fontSize: 14, color: 'var(--ink-2)' }}>
              Are you sure you want to re-enable{' '}
              <strong style={{ color: 'var(--ink)' }}>
                {enableTarget.firstName} {enableTarget.lastName}
              </strong>
              ?
            </p>
            <div
              style={{
                padding: '11px 14px',
                borderRadius: 12,
                background: 'var(--surface-subtle)',
                border: '1px solid var(--border)',
                fontSize: 13,
              }}
            >
              <div><strong>Email:</strong> {enableTarget.email}</div>
              <div><strong>Role:</strong> {enableTarget.role}</div>
              <div className="mono" style={{ color: 'var(--ink-3)', marginTop: 4 }}>{enableTarget.id}</div>
            </div>
          </div>
        )}
      </Modal>

      {/* Super Admin Reset Password Modal */}
      <Modal
        open={Boolean(resetTarget)}
        onClose={() => {
          setResetTarget(null);
          setTempPassword('');
        }}
        title="Reset User Password"
        subtitle="The user will be required to set a new password on their next login."
        footer={
          <>
            <button
              className="btn btn-secondary"
              onClick={() => {
                setResetTarget(null);
                setTempPassword('');
              }}
            >
              Cancel
            </button>
            <button
              className="btn btn-primary"
              form="resetPasswordForm"
              type="submit"
              disabled={submitting || tempPassword.length < 8}
            >
              {submitting ? 'Resetting…' : 'Confirm Reset'}
            </button>
          </>
        }
      >
        {resetTarget && (
          <form id="resetPasswordForm" onSubmit={handleConfirmResetPassword}>
            <div
              style={{
                padding: '11px 14px',
                borderRadius: 12,
                background: 'var(--surface-subtle)',
                border: '1px solid var(--border)',
                fontSize: 13,
                marginBottom: 16,
              }}
            >
              <div><strong>User:</strong> {resetTarget.name}</div>
              <div><strong>Email:</strong> {resetTarget.email}</div>
              <div><strong>Role:</strong> {resetTarget.role}</div>
            </div>

            <div className="field">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                <label htmlFor="temp-password" style={{ marginBottom: 0 }}>Temporary Password (min 8 chars)</label>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  style={{ padding: '2px 8px', fontSize: 12 }}
                  onClick={generateTempPassword}
                >
                  Generate
                </button>
              </div>
              <div style={{ display: 'flex', gap: 8 }}>
                <input
                  id="temp-password"
                  className="input mono"
                  type="text"
                  required
                  minLength={8}
                  placeholder="Enter or generate temporary password"
                  value={tempPassword}
                  onChange={(e) => setTempPassword(e.target.value)}
                />
                {tempPassword && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => {
                      navigator.clipboard?.writeText(tempPassword);
                      pushToast('info', 'Temporary password copied to clipboard.');
                    }}
                  >
                    Copy
                  </button>
                )}
              </div>
              <span className="cell-sub" style={{ marginTop: 6 }}>
                Share this temporary password securely with the user. It will be required once before they set their own password.
              </span>
            </div>
          </form>
        )}
      </Modal>

      {/* Client History Drawer */}
      <Drawer
        open={Boolean(historyClient)}
        onClose={() => setHistoryClient(null)}
        title={historyClient ? `${historyClient.firstName} ${historyClient.lastName}` : 'Client History'}
        subtitle={historyClient ? `Client ID: ${historyClient.id}` : ''}
      >
        {historyData.loading ? (
          <div className="empty-state"><p>Loading client history…</p></div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 22 }}>
            <div>
              <h4 className="h-good" style={{ margin: '0 0 10px', fontSize: 13.5, textTransform: 'uppercase', letterSpacing: '0.06em', color: 'var(--ink-3)' }}>
                Subscriptions ({historyData.subs.length})
              </h4>
              {historyData.subs.length === 0 ? (
                <p className="cell-sub">No subscriptions yet.</p>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
                  {historyData.subs.map((s) => (
                    <div key={s.id} className="timeline-item" style={{ justifyContent: 'space-between', alignItems: 'center' }}>
                      <div>
                        <strong style={{ fontSize: 14 }}>{s.planName}</strong>
                        <span className="cell-sub">{s.startDate} → {s.endDate}</span>
                      </div>
                      <div style={{ textAlign: 'right', display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 4 }}>
                        <span className={`badge badge-${s.status.toLowerCase()}`}>{s.status}</span>
                        {s.status === 'PAUSED' && s.pauseUntil && (
                          <span className="cell-sub" style={{ color: 'var(--warning)' }}>Paused until {s.pauseUntil}</span>
                        )}
                        {s.status === 'SCHEDULED' && (
                          <span className="cell-sub" style={{ color: 'var(--ink-2)' }}>Starts {s.startDate}</span>
                        )}
                        {s.overdueDays > 0 && (
                          <span className="cell-sub" style={{ color: 'var(--danger)' }}>{s.overdueDays}d overdue</span>
                        )}
                        {s.status === 'ACTIVE' && (
                          <button
                            className="btn btn-secondary btn-sm"
                            style={{ marginTop: 2 }}
                            onClick={() => openPauseModal({ subscription: s })}
                          >
                            Pause
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div>
              <h4 className="h-good" style={{ margin: '0 0 10px', fontSize: 13.5, textTransform: 'uppercase', letterSpacing: '0.06em', color: 'var(--ink-3)' }}>
                Payments ({historyData.payments.length})
              </h4>
              {historyData.payments.length === 0 ? (
                <p className="cell-sub">No payments recorded yet.</p>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
                  {historyData.payments.map((p) => (
                    <div key={p.id} className="timeline-item" style={{ justifyContent: 'space-between', alignItems: 'center' }}>
                      <div>
                        <strong style={{ fontSize: 14 }}>{formatMoney(p.amount)}</strong>
                        <span className="cell-sub">Paid {p.paidOn} · {p.method} {p.transactionRef ? `(${p.transactionRef})` : ''}</span>
                        <span className="cell-sub">By {p.updatedBy}</span>
                      </div>
                      <div style={{ textAlign: 'right' }}>
                        <span className={`badge badge-${p.status.toLowerCase()}`}>{p.status}</span>
                        {p.daysLate > 0 && <span className="cell-sub" style={{ color: 'var(--warning)' }}>{p.daysLate}d late</span>}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </Drawer>

      <ToastStack toasts={toasts} />
    </>
  );
}

export default App;
