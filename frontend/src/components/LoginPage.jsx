import { useState } from 'react';
import { motion } from 'framer-motion';
import {
  Bell,
  CreditCard,
  Eye,
  EyeOff,
  Lock,
  Mail,
  ShieldCheck,
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Users,
} from 'lucide-react';
import { forgotPassword, login } from '../services/api';

export function LoginPage({ onAuthenticated, onToast }) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPw, setShowPw] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [shakeKey, setShakeKey] = useState(0);

  // Forgot password mode
  const [forgotMode, setForgotMode] = useState(false);
  const [resetReason, setResetReason] = useState('');
  const [resetSubmitted, setResetSubmitted] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const session = await login(email.trim(), password);
      if (session.user.mustChangePassword) {
        onToast('info', 'Please set a new password to continue.');
      } else {
        onToast('success', `Welcome back, ${session.user.firstName}!`);
      }
      onAuthenticated(session);
    } catch (err) {
      setError(err.message || 'Invalid credentials or backend offline.');
      setShakeKey((k) => k + 1);
    } finally {
      setLoading(false);
    }
  };

  const handleForgotSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const res = await forgotPassword(email.trim(), resetReason.trim());
      setResetSubmitted(res?.message || 'If an account exists for that email, a password reset request has been sent to the Super Admin.');
      setResetReason('');
    } catch (err) {
      setError(err.message || 'Could not submit password reset request.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-shell">
      <section className="login-hero">
        <div className="orb orb-a" />
        <div className="orb orb-b" />
        <div className="orb orb-c" />

        <div className="brand-row">
          <img className="brand-logo" src={`${import.meta.env.BASE_URL}logo.png`} alt="" />
          <div>
            <span className="brand-name">Unstoppable Fitness</span>
            <span className="brand-sub">Subscription Manager</span>
          </div>
        </div>

        <motion.div
          className="hero-copy"
          initial={{ opacity: 0, y: 24 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.6, ease: [0.22, 1, 0.36, 1] }}
        >
          <div className="hero-pill">
            <span className="dot" />
            Role-Aware Staff Workspace
          </div>
          <h1>Manage memberships, renewals &amp; alerts effortlessly.</h1>
          <p>
            One unified sign-in that tailors the entire workspace to Super Admins, Admins, and Operations staff — complete with payment audit trails and automated WhatsApp reminders.
          </p>

          <div className="hero-features">
            <motion.div
              className="hero-feature"
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.16, duration: 0.45 }}
            >
              <Bell size={18} />
              <div>
                <strong>Smart Reminders</strong>
                <span>-2d, expiry day &amp; +2d alerts</span>
              </div>
            </motion.div>
            <motion.div
              className="hero-feature"
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.24, duration: 0.45 }}
            >
              <CreditCard size={18} />
              <div>
                <strong>Payment Ledger</strong>
                <span>Immutable history by client ID</span>
              </div>
            </motion.div>
            <motion.div
              className="hero-feature"
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.32, duration: 0.45 }}
            >
              <ShieldCheck size={18} />
              <div>
                <strong>Strict RBAC</strong>
                <span>Admin, Super Admin &amp; Ops only</span>
              </div>
            </motion.div>
            <motion.div
              className="hero-feature"
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.4, duration: 0.45 }}
            >
              <Users size={18} />
              <div>
                <strong>10-Day Expiry Guard</strong>
                <span>Safe overdue lifecycle control</span>
              </div>
            </motion.div>
          </div>
        </motion.div>

        <div className="hero-footer">
          {/*<span>Spring Boot + JWT + PostgreSQL</span>*/}
          <span></span><span>v1.0 Staff Console</span>
        </div>
      </section>

      <section className="login-panel">
        <motion.div
          key={shakeKey}
          className="login-card"
          initial={shakeKey > 0 ? { x: 0 } : { opacity: 0, y: 18 }}
          animate={shakeKey > 0 ? { x: [0, -8, 8, -5, 5, 0] } : { opacity: 1, y: 0 }}
          transition={shakeKey > 0 ? { duration: 0.36 } : { duration: 0.5, ease: [0.22, 1, 0.36, 1] }}
        >
          <img className="brand-logo login-logo-mobile" src={`${import.meta.env.BASE_URL}logo.png`} alt="Unstoppable Fitness" />

          {forgotMode ? (
            <>
              <h2>Reset your password</h2>
              <p className="login-subtitle">
                Raise a reset request to the Super Admin. Once reset, you&apos;ll set a new password on your next login.
              </p>

              {error && (
                <div className="error-banner" role="alert">
                  <AlertCircle size={16} />
                  <span>{error}</span>
                </div>
              )}

              {resetSubmitted ? (
                <div
                  style={{
                    padding: '14px 16px',
                    borderRadius: 12,
                    background: 'var(--success-soft)',
                    border: '1px solid #a7f3d0',
                    color: 'var(--success)',
                    fontSize: 13.5,
                    display: 'flex',
                    gap: 10,
                    alignItems: 'flex-start',
                    marginBottom: 18,
                  }}
                >
                  <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 2 }} />
                  <span>{resetSubmitted}</span>
                </div>
              ) : (
                <form onSubmit={handleForgotSubmit}>
                  <div className="field">
                    <label htmlFor="reset-email">Account email address</label>
                    <div className="input-wrap">
                      <Mail className="lead-icon" size={17} />
                      <input
                        id="reset-email"
                        type="email"
                        className="input with-lead"
                        placeholder="name@company.com"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        required
                        autoComplete="username"
                      />
                    </div>
                  </div>

                  <div className="field">
                    <label htmlFor="reset-reason">Reason (optional)</label>
                    <textarea
                      id="reset-reason"
                      className="textarea"
                      rows={3}
                      maxLength={500}
                      placeholder="e.g. Forgot password, locked out"
                      value={resetReason}
                      onChange={(e) => setResetReason(e.target.value)}
                    />
                  </div>

                  <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
                    {loading ? 'Sending request…' : 'Send Reset Request'}
                  </button>
                </form>
              )}

              <button
                type="button"
                className="btn btn-ghost btn-block"
                style={{ marginTop: 12 }}
                onClick={() => {
                  setForgotMode(false);
                  setResetSubmitted('');
                  setError('');
                }}
              >
                <ArrowLeft size={16} />
                Back to Sign in
              </button>
            </>
          ) : (
            <>
              <h2>Sign in to your account</h2>
              <p className="login-subtitle">
                Your dashboard automatically adapts to your assigned role.
              </p>

              {error && (
                <div className="error-banner" role="alert">
                  <AlertCircle size={16} />
                  <span>{error}</span>
                </div>
              )}

              <form onSubmit={handleSubmit}>
                <div className="field">
                  <label htmlFor="email">Email address</label>
                  <div className="input-wrap">
                    <Mail className="lead-icon" size={17} />
                    <input
                      id="email"
                      type="email"
                      className="input with-lead"
                      placeholder="name@company.com"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      required
                      autoComplete="username"
                    />
                  </div>
                </div>

                <div className="field">
                  <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 }}>
                    <label htmlFor="password" style={{ marginBottom: 0 }}>Password</label>
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      style={{ padding: '2px 6px', fontSize: 12, color: 'var(--primary)' }}
                      onClick={() => {
                        setForgotMode(true);
                        setError('');
                        setResetSubmitted('');
                      }}
                    >
                      Forgot password?
                    </button>
                  </div>
                  <div className="input-wrap">
                    <Lock className="lead-icon" size={17} />
                    <input
                      id="password"
                      type={showPw ? 'text' : 'password'}
                      className="input with-lead with-trail"
                      placeholder="Enter your password"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      required
                      autoComplete="current-password"
                    />
                    <button
                      type="button"
                      className="trail-btn"
                      onClick={() => setShowPw((v) => !v)}
                      aria-label={showPw ? 'Hide password' : 'Show password'}
                    >
                      {showPw ? <EyeOff size={17} /> : <Eye size={17} />}
                    </button>
                  </div>
                </div>

                <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
                  {loading ? 'Signing in…' : (
                    <>
                      Continue to Dashboard
                      <ArrowRight size={17} />
                    </>
                  )}
                </button>
              </form>
            </>
          )}
        </motion.div>
      </section>
    </div>
  );
}
