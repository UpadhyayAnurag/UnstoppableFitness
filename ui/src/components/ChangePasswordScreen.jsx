import { useState } from 'react';
import { motion } from 'framer-motion';
import { AlertCircle, CheckCircle2, Eye, EyeOff, KeyRound, Lock, LogOut } from 'lucide-react';
import { changePassword } from '../services/api';

export function ChangePasswordScreen({ session, onPasswordChanged, onLogout, onUnauthorized, onToast }) {
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showCurrent, setShowCurrent] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (newPassword.length < 8) {
      setError('New password must be at least 8 characters long.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }
    if (newPassword === currentPassword) {
      setError('New password must be different from your current password.');
      return;
    }

    setSubmitting(true);
    try {
      const updatedUser = await changePassword({
        token: session.token,
        currentPassword,
        newPassword,
        onUnauthorized,
      });
      onToast('success', 'Password updated! Continuing to your account.');
      onPasswordChanged(updatedUser);
    } catch (err) {
      setError(err.message || 'Failed to update password.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="restricted-shell">
      <motion.div
        className="restricted-card"
        style={{ textAlign: 'left', maxWidth: 460 }}
        initial={{ opacity: 0, y: 20, scale: 0.97 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ type: 'spring', stiffness: 360, damping: 28 }}
      >
        <div
          className="restricted-icon"
          style={{ background: 'var(--primary-soft)', color: 'var(--primary)', marginBottom: 18 }}
        >
          <KeyRound size={28} />
        </div>
        <h2 style={{ margin: '0 0 6px', fontSize: 23, letterSpacing: '-0.025em', textAlign: 'center' }}>
          Set a New Password
        </h2>
        <p style={{ margin: '0 0 22px', color: 'var(--ink-2)', fontSize: 13.5, lineHeight: 1.55, textAlign: 'center' }}>
          Hi <strong>{session.user.firstName}</strong>, you must change your temporary password before continuing.
        </p>

        {error && (
          <div className="error-banner" role="alert">
            <AlertCircle size={16} />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="cp-current">Current / Temporary Password</label>
            <div className="input-wrap">
              <Lock className="lead-icon" size={16} />
              <input
                id="cp-current"
                type={showCurrent ? 'text' : 'password'}
                className="input with-lead with-trail"
                required
                autoComplete="current-password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
              />
              <button
                type="button"
                className="trail-btn"
                onClick={() => setShowCurrent((v) => !v)}
                aria-label={showCurrent ? 'Hide password' : 'Show password'}
              >
                {showCurrent ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
          </div>

          <div className="field">
            <label htmlFor="cp-new">New Password (min 8 characters)</label>
            <div className="input-wrap">
              <Lock className="lead-icon" size={16} />
              <input
                id="cp-new"
                type={showNew ? 'text' : 'password'}
                className="input with-lead with-trail"
                required
                minLength={8}
                autoComplete="new-password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
              />
              <button
                type="button"
                className="trail-btn"
                onClick={() => setShowNew((v) => !v)}
                aria-label={showNew ? 'Hide password' : 'Show password'}
              >
                {showNew ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
          </div>

          <div className="field">
            <label htmlFor="cp-confirm">Confirm New Password</label>
            <div className="input-wrap">
              <Lock className="lead-icon" size={16} />
              <input
                id="cp-confirm"
                type={showNew ? 'text' : 'password'}
                className="input with-lead"
                required
                minLength={8}
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
            </div>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 20 }}>
            <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
              <CheckCircle2 size={16} />
              {submitting ? 'Updating Password…' : 'Update Password & Continue'}
            </button>
            <button type="button" className="btn btn-secondary btn-block" onClick={onLogout} disabled={submitting}>
              <LogOut size={15} />
              Sign out
            </button>
          </div>
        </form>
      </motion.div>
    </div>
  );
}
