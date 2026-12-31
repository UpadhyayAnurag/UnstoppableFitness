import { motion } from 'framer-motion';
import {
  AlertTriangle,
  ArrowRight,
  Bell,
  Clock,
  CreditCard,
  LogOut,
  Plus,
  Repeat,
  ShieldAlert,
  ShieldCheck,
  Tag,
  UserPlus,
  Users,
} from 'lucide-react';
import { AnimatedNumber } from './AnimatedNumber';
import { formatMoney } from '../services/api';

const container = {
  hidden: { opacity: 0 },
  show: { opacity: 1, transition: { staggerChildren: 0.06 } },
};
const item = {
  hidden: { opacity: 0, y: 14 },
  show: { opacity: 1, y: 0, transition: { duration: 0.35, ease: [0.22, 1, 0.36, 1] } },
};

function ReminderTimelineCard() {
  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h3 className="h-good">Automated WhatsApp Cadence</h3>
          <p>Sent to client &amp; every Admin (deduplicated via notification log)</p>
        </div>
        <span className="badge badge-active">
          <Bell size={12} /> Scheduled 09:00
        </span>
      </div>
      <div className="card-body">
        <div className="timeline">
          <div className="timeline-item">
            <div className="timeline-icon" style={{ background: '#fdecee', color: '#d5121f' }}>
              <Clock size={16} />
            </div>
            <div>
              <strong style={{ fontSize: 13.5 }}>2 Days Before Expiry</strong>
              <span className="cell-sub">Template: <span className="mono">gym_expiry_before_2_days</span></span>
            </div>
          </div>
          <div className="timeline-item">
            <div className="timeline-icon" style={{ background: '#fffbeb', color: '#d97706' }}>
              <Bell size={16} />
            </div>
            <div>
              <strong style={{ fontSize: 13.5 }}>On Expiry Day</strong>
              <span className="cell-sub">Template: <span className="mono">gym_expiry_today</span></span>
            </div>
          </div>
          <div className="timeline-item">
            <div className="timeline-icon" style={{ background: '#fff1f2', color: '#e11d48' }}>
              <AlertTriangle size={16} />
            </div>
            <div>
              <strong style={{ fontSize: 13.5 }}>2 Days After Expiry</strong>
              <span className="cell-sub">Template: <span className="mono">gym_expiry_after_2_days</span></span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export function RoleOverview({
  user,
  plans,
  users,
  expirable,
  latePayments,
  onNavigate,
  onOpenActivate,
  onOpenRenew,
  onOpenCreatePlan,
  onOpenCreateUser,
  onExpire,
}) {
  const role = user.role;
  const clientsCount = users.filter((u) => u.role === 'CLIENT').length;
  const opsCount = users.filter((u) => u.role === 'OPS').length;
  const adminsCount = users.filter((u) => u.role === 'ADMIN' || u.role === 'SUPER_ADMIN').length;
  const lateTotal = latePayments.reduce((acc, p) => acc + Number(p.amount || 0), 0);

  const bannerCopy = {
    SUPER_ADMIN: {
      title: `Command Center - Welcome, ${user.firstName}`,
      desc: 'Full platform governance: provision Admins, Ops, and Clients, configure plans and discounts, monitor overdue expirations, and audit payment logs.',
    },
    ADMIN: {
      title: `Admin Operations - Welcome, ${user.firstName}`,
      desc: 'Create plans and seasonal discounts, onboard Ops staff and Clients, track late payments, and manage the 10-day overdue expiration queue.',
    },
    OPS: {
      title: `Front-Desk Ops - Ready, ${user.firstName}`,
      desc: 'Quickly activate new client memberships, record renewals (repeat last plan or switch), and expire overdue subscriptions past the 10-day mark.',
    },
  }[role];

  const kpis =
    role === 'SUPER_ADMIN'
      ? [
          { label: 'Active Plans', value: plans.length, foot: 'Available for enrollment', icon: Tag, bg: '#ecebeb', fg: '#111010' },
          { label: 'Total Staff & Admins', value: adminsCount + opsCount, foot: `${adminsCount} admins · ${opsCount} ops`, icon: ShieldCheck, bg: '#fdecee', fg: '#d5121f' },
          { label: 'Clients', value: clientsCount, foot: 'Registered client profiles', icon: Users, bg: '#f0eeee', fg: '#4d4949' },
          { label: 'Expirable (10+ days)', value: expirable.length, foot: 'Ready for manual expire', icon: AlertTriangle, bg: '#fff1f2', fg: '#e11d48' },
        ]
      : role === 'ADMIN'
      ? [
          { label: 'Active Plans', value: plans.length, foot: 'Discounts active on eligible plans', icon: Tag, bg: '#fdecee', fg: '#d5121f' },
          { label: 'Ops Team', value: opsCount, foot: 'Active front-desk staff', icon: Users, bg: '#f0eeee', fg: '#4d4949' },
          { label: 'Expirable (10+ days)', value: expirable.length, foot: 'Overdue subscriptions to close', icon: AlertTriangle, bg: '#fff1f2', fg: '#e11d48' },
          { label: 'Late Payments (30d)', value: lateTotal, prefix: '₹', decimals: 0, foot: `${latePayments.length} late receipt(s)`, icon: CreditCard, bg: '#fffbeb', fg: '#d97706' },
        ]
      : [
          { label: 'Expirable Queue', value: expirable.length, foot: 'Overdue 10+ days — action needed', icon: AlertTriangle, bg: '#fff1f2', fg: '#e11d48' },
          { label: 'Clients', value: clientsCount, foot: 'View full payment & sub history', icon: Users, bg: '#f0eeee', fg: '#4d4949' },
          { label: 'Active Plans', value: plans.length, foot: 'Read-only catalog', icon: Tag, bg: '#fdecee', fg: '#d5121f' },
          { label: 'Late Receipts', value: latePayments.length, foot: 'Past 30-day window', icon: CreditCard, bg: '#fffbeb', fg: '#d97706' },
        ];

  return (
    <motion.div variants={container} initial="hidden" animate="show">
      <motion.div variants={item} className={`hero-banner role-${role}`}>
        <div style={{ position: 'relative', zIndex: 1 }}>
          <h2>{bannerCopy.title}</h2>
          <p>{bannerCopy.desc}</p>
        </div>
        <div className="banner-actions">
          <button className="btn btn-banner-solid" onClick={onOpenActivate}>
            <Plus size={16} />
            Activate Subscription
          </button>
          <button className="btn btn-banner" onClick={onOpenRenew}>
            <Repeat size={15} />
            Record Payment
          </button>
          {(role === 'SUPER_ADMIN' || role === 'ADMIN') && (
            <button className="btn btn-banner" onClick={onOpenCreatePlan}>
              <Tag size={15} />
              New Plan
            </button>
          )}
          <button className="btn btn-banner" onClick={onOpenCreateUser}>
            <UserPlus size={15} />
            {role === 'SUPER_ADMIN' ? 'Add User' : role === 'ADMIN' ? 'Add Staff / Client' : 'Add Client'}
          </button>
        </div>
      </motion.div>

      <motion.div variants={item} className="kpi-grid">
        {kpis.map((k) => {
          const Icon = k.icon;
          return (
            <div key={k.label} className="kpi-card">
              <div className="kpi-top">
                <span className="kpi-label">{k.label}</span>
                <span className="kpi-icon" style={{ background: k.bg, color: k.fg }}>
                  <Icon size={17} />
                </span>
              </div>
              <div className="kpi-value">
                <AnimatedNumber value={k.value} prefix={k.prefix || ''} decimals={k.decimals || 0} />
              </div>
              <div className="kpi-foot">{k.foot}</div>
            </div>
          );
        })}
      </motion.div>

      <motion.div variants={item} className="two-col">
        <div className="card">
          <div className="card-header">
            <div>
              <h3 className="h-alert">Expirable Queue (2+ Days Overdue)</h3>
              <p>Manual expiration guard — only eligible ACTIVE subscriptions appear here</p>
            </div>
            <button className="btn btn-ghost btn-sm" onClick={() => onNavigate('subscriptions')}>
              View all <ArrowRight size={14} />
            </button>
          </div>
          {expirable.length === 0 ? (
            <div className="empty-state">
              <ShieldCheck size={34} />
              <h4>All caught up!</h4>
              <p>No active subscriptions are currently overdue by 10 or more days.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Client</th>
                    <th>Plan</th>
                    <th>Overdue</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {expirable.slice(0, 5).map((s) => (
                    <tr key={s.id}>
                      <td>
                        <span className="cell-primary">{s.clientName}</span>
                        <span className="cell-sub">Ended {s.endDate}</span>
                      </td>
                      <td>{s.planName}</td>
                      <td>
                        <span className="badge badge-overdue">{s.overdueDays} days</span>
                      </td>
                      <td>
                        <button className="btn btn-danger btn-sm" onClick={() => onExpire(s.id)}>
                          Expire
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <ReminderTimelineCard />
      </motion.div>

      {latePayments.length > 0 && (
        <motion.div variants={item} className="card" style={{ marginTop: 18 }}>
          <div className="card-header">
            <div>
              <h3 className="h-alert">Recent Late Payments</h3>
              <p>Payments settled after their due date</p>
            </div>
            <button className="btn btn-ghost btn-sm" onClick={() => onNavigate('payments')}>
              Open report <ArrowRight size={14} />
            </button>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Client</th>
                  <th>Amount</th>
                  <th>Paid On</th>
                  <th>Days Late</th>
                  <th>Method</th>
                </tr>
              </thead>
              <tbody>
                {latePayments.slice(0, 4).map((p) => (
                  <tr key={p.id}>
                    <td className="cell-primary">{p.clientName}</td>
                    <td>{formatMoney(p.amount)}</td>
                    <td>{p.paidOn}</td>
                    <td><span className="badge badge-warn">{p.daysLate}d late</span></td>
                    <td><span className="badge badge-muted">{p.method}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </motion.div>
      )}
    </motion.div>
  );
}

export function ClientRestrictedView({ user, onLogout }) {
  return (
    <div className="restricted-shell">
      <motion.div
        className="restricted-card"
        initial={{ opacity: 0, y: 20, scale: 0.96 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ type: 'spring', stiffness: 360, damping: 28 }}
      >
        <div className="restricted-icon">
          <ShieldAlert size={30} />
        </div>
        <h2 style={{ margin: '0 0 8px', fontSize: 24, letterSpacing: '-0.025em' }}>
          Staff Portal Only
        </h2>
        <p style={{ margin: '0 0 22px', color: 'var(--ink-2)', fontSize: 14.5, lineHeight: 1.6 }}>
          Hi <strong>{user.firstName}</strong>, client-specific dashboard operations are not enabled yet. Your account is protected by role-based access control and you will still receive WhatsApp renewal reminders automatically.
        </p>
        <div
          style={{
            padding: '12px 14px',
            borderRadius: 12,
            background: 'var(--surface-subtle)',
            border: '1px solid var(--border)',
            fontSize: 12.5,
            color: 'var(--ink-2)',
            marginBottom: 24,
          }}
        >
          Signed in as <strong>{user.email}</strong> · Role: <span className="badge badge-expired">CLIENT</span>
        </div>
        <button className="btn btn-primary btn-block" onClick={onLogout}>
          <LogOut size={16} />
          Return to Login
        </button>
      </motion.div>
    </div>
  );
}
