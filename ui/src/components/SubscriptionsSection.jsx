import { motion } from 'framer-motion';
import { AlertTriangle, Plus, Repeat, ShieldCheck } from 'lucide-react';

export function SubscriptionsSection({ expirable, onOpenActivate, onOpenRenew, onExpire, onViewClient }) {
  return (
    <div>
      <div className="toolbar">
        <div>
          <h3 style={{ margin: 0, fontSize: 16 }}>Subscription Lifecycle</h3>
          <p className="cell-sub">Activate first plans, record renewals (repeat or switch plan), and expire 10+ day overdue records.</p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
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
            <h3>Expirable Subscriptions (10+ Days Overdue)</h3>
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
                      <span className="cell-sub mono">{s.clientId}</span>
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
