import { motion } from 'framer-motion';
import { CheckCircle2, KeyRound, ShieldCheck, XCircle } from 'lucide-react';
import { roleMeta } from '../services/api';

function formatTimestamp(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString();
}

export function PasswordResetsSection({ requests = [], onOpenResolve, onReject }) {
  const pendingCount = requests.filter((r) => r.status === 'PENDING').length;

  return (
    <motion.div
      className="card"
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3 }}
    >
      <div className="card-header">
        <div>
          <h3 className="h-warn">Password Reset Requests</h3>
          <p>Approve forgot-password requests by setting a temporary password. Users must change it on next login.</p>
        </div>
        <span className={`badge ${pendingCount > 0 ? 'badge-warn' : 'badge-active'}`}>
          {pendingCount > 0 ? <KeyRound size={12} /> : <ShieldCheck size={12} />}
          {pendingCount} pending
        </span>
      </div>

      {requests.length === 0 ? (
        <div className="empty-state">
          <ShieldCheck size={36} />
          <h4>No password reset requests</h4>
          <p>When users submit Forgot Password on the login screen, their requests appear here.</p>
        </div>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>User</th>
                <th>Role</th>
                <th>Reason</th>
                <th>Requested</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {requests.map((r) => {
                const meta = roleMeta[r.userRole] || roleMeta.CLIENT;
                const badgeClass =
                  r.status === 'PENDING'
                    ? 'badge-warn'
                    : r.status === 'RESOLVED'
                    ? 'badge-active'
                    : 'badge-expired';
                return (
                  <tr key={r.id}>
                    <td>
                      <span className="cell-primary">{r.userName}</span>
                      <span className="cell-sub">{r.userEmail}</span>
                    </td>
                    <td>
                      <span className={`badge ${meta.badge}`}>{meta.label}</span>
                    </td>
                    <td style={{ maxWidth: 260 }}>
                      <span style={{ fontSize: 13, color: 'var(--ink-2)' }}>{r.reason || '—'}</span>
                    </td>
                    <td>
                      <span style={{ fontSize: 12.5 }}>{formatTimestamp(r.requestedAt)}</span>
                      {r.resolvedAt && (
                        <span className="cell-sub">
                          Handled {formatTimestamp(r.resolvedAt)}
                          {r.resolvedByEmail ? ` by ${r.resolvedByEmail}` : ''}
                        </span>
                      )}
                    </td>
                    <td>
                      <span className={`badge ${badgeClass}`}>{r.status}</span>
                    </td>
                    <td>
                      {r.status === 'PENDING' ? (
                        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                          <button
                            className="btn btn-primary btn-sm"
                            onClick={() => onOpenResolve(r)}
                          >
                            <CheckCircle2 size={13} /> Reset Password
                          </button>
                          <button
                            className="btn btn-danger btn-sm"
                            onClick={() => onReject(r)}
                          >
                            <XCircle size={13} /> Reject
                          </button>
                        </div>
                      ) : (
                        <span className="cell-sub">Closed</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </motion.div>
  );
}
