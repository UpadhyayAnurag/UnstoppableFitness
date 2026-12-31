import { motion } from 'framer-motion';
import { AlertTriangle, PauseCircle, Plus, Repeat, ShieldCheck } from 'lucide-react';

export function SubscriptionsSection({
  expirable,
  paused = [],
  onOpenActivate,
  onOpenRenew,
  onOpenPause,
  onExpire,
  onViewClient,
}) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      <div className="toolbar" style={{ marginBottom: 0 }}>
        <div>
          <h3 style={{ margin: 0, fontSize: 16 }}>Subscription Lifecycle</h3>
          <p className="cell-sub">Activate first plans, record renewals, pause memberships (up to 900 days), and expire overdue records.</p>
        </div>
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <button className="btn btn-secondary" onClick={onOpenPause}>
            <PauseCircle size={15} />
            Pause Membership
          </button>
          <button className="btn btn-secondary" onClick={onOpenRenew}>
            <Repeat size={15} />
            Renew / Record Payment
          </button>
          <button className="btn btn-primary" onClick={onOpenActivate}>
            <Plus size={16} />
            Activate Subscription
          </button>
        </div>
      </div>

      <motion.div
        className="card"
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3 }}
      >
        <div className="card-header">
          <div>
            <h3 className="h-warn">Paused Subscriptions</h3>
            <p>Active memberships temporarily on hold — they auto-resume on their scheduled date</p>
          </div>
          <span className={`badge ${paused.length > 0 ? 'badge-paused' : 'badge-muted'}`}>
            <PauseCircle size={12} />
            {paused.length} paused
          </span>
        </div>

        {paused.length === 0 ? (
          <div className="empty-state">
            <PauseCircle size={34} />
            <h4>No paused subscriptions</h4>
            <p>Pause an active membership to postpone its end date by up to 900 days.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Client</th>
                  <th>Plan</th>
                  <th>Paused On</th>
                  <th>Resumes On</th>
                  <th>New Expiry Date</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {paused.map((s) => (
                  <tr key={s.id}>
                    <td>
                      <span className="cell-primary">{s.clientName}</span>
                      {/* <span className="cell-sub mono">{s.clientId}</span> */}
                    </td>
                    <td>{s.planName}</td>
                    <td>{s.pausedOn || '—'}</td>
                    <td>{s.pauseUntil || '—'}</td>
                    <td><strong>{s.endDate}</strong></td>
                    <td>
                      <span className="badge badge-paused">{s.status}</span>
                    </td>
                    <td>
                      <button
                        className="btn btn-secondary btn-sm"
                        onClick={() => onViewClient({ id: s.clientId, firstName: s.clientName.split(' ')[0], lastName: s.clientName.split(' ').slice(1).join(' ') })}
                      >
                        History
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </motion.div>

      <motion.div
        className="card"
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.3, delay: 0.05 }}
      >
        <div className="card-header">
          <div>
            <h3 className="h-alert">Expirable Subscriptions (2+ Days Overdue)</h3>
            <p>Subscriptions strictly eligible for manual expiration right now</p>
          </div>
          <span className={`badge ${expirable.length > 0 ? 'badge-overdue' : 'badge-active'}`}>
            {expirable.length > 0 ? <AlertTriangle size={12} /> : <ShieldCheck size={12} />}
            {expirable.length} eligible
          </span>
        </div>

        {expirable.length === 0 ? (
          <div className="empty-state">
            <ShieldCheck size={36} />
            <h4>No expirable subscriptions</h4>
            <p>Every ACTIVE subscription is either current or less than 10 days overdue.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Client</th>
                  <th>Plan</th>
                  <th>Start Date</th>
                  <th>Expiry Date</th>
                  <th>Overdue</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {expirable.map((s) => (
                  <tr key={s.id}>
                    <td>
                      <span className="cell-primary">{s.clientName}</span>
                      {/* <span className="cell-sub mono">{s.clientId}</span> */}
                    </td>
                    <td>{s.planName}</td>
                    <td>{s.startDate}</td>
                    <td>{s.endDate}</td>
                    <td>
                      <span className="badge badge-overdue">{s.overdueDays} days overdue</span>
                    </td>
                    <td>
                      <div style={{ display: 'flex', gap: 8 }}>
                        <button
                          className="btn btn-secondary btn-sm"
                          onClick={() => onViewClient({ id: s.clientId, firstName: s.clientName.split(' ')[0], lastName: s.clientName.split(' ').slice(1).join(' ') })}
                        >
                          History
                        </button>
                        <button className="btn btn-danger btn-sm" onClick={() => onExpire(s.id)}>
                          Expire
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </motion.div>
    </div>
  );
}
