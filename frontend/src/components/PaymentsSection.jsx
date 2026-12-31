import { useRef, useState } from 'react';
import { motion } from 'framer-motion';
import { CreditCard, Search } from 'lucide-react';
import { formatMoney } from '../services/api';

const clientLabel = (c) => `${c.firstName} ${c.lastName} (${c.email})`;

export function PaymentsSection({
  latePayments,
  fromDate,
  toDate,
  onChangeRange,
  clients,
  onLoadClientPayments,
}) {
  const [selectedClientId, setSelectedClientId] = useState('');
  const [clientPayments, setClientPayments] = useState(null);
  const [loading, setLoading] = useState(false);

  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [activeIndex, setActiveIndex] = useState(0);
  const latestRequest = useRef(0);

  // Once a client is picked the box shows their label, so list everyone again on refocus
  const selected = clients.find((c) => String(c.id) === selectedClientId);
  const term = selected ? '' : query.trim().toLowerCase();
  const matches = clients.filter((c) =>
    `${c.firstName} ${c.lastName} ${c.email} ${c.phone || ''}`.toLowerCase().includes(term)
  );

  const handleLookup = async (id) => {
    const request = ++latestRequest.current;
    setSelectedClientId(id);
    setClientPayments(null);
    if (!id) return;
    setLoading(true);
    try {
      const page = await onLoadClientPayments(id);
      // Ignore a slow response for a client that is no longer selected
      if (request === latestRequest.current) setClientPayments(page?.content || []);
    } finally {
      if (request === latestRequest.current) setLoading(false);
    }
  };

  const pickClient = (c) => {
    setQuery(clientLabel(c));
    setOpen(false);
    handleLookup(String(c.id));
  };

  const handleChange = (e) => {
    setQuery(e.target.value);
    setActiveIndex(0);
    setOpen(true);
    if (selectedClientId) handleLookup('');
  };

  const handleKeyDown = (e) => {
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      const step = e.key === 'ArrowDown' ? 1 : -1;
      setOpen(true);
      setActiveIndex((i) => Math.max(0, Math.min(i + step, matches.length - 1)));
    } else if (e.key === 'Enter' && open && matches[activeIndex]) {
      e.preventDefault();
      pickClient(matches[activeIndex]);
    } else if (e.key === 'Escape') {
      setOpen(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      <motion.div className="card" style={{ overflow: 'visible', position: 'relative', zIndex: 2 }} initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }}>
        <div className="card-header">
          <div>
            <h3 className="h-good">Client Payment History (by clientId = userId)</h3>
            <p>Full immutable payment audit trail stored per client</p>
          </div>
          <div className="search-box">
            <Search size={16} />
            <input
              type="text"
              className="input"
              placeholder="Search name, email or phone…"
              aria-label="Search client"
              autoComplete="off"
              value={query}
              onChange={handleChange}
              onFocus={() => setOpen(true)}
              onClick={() => setOpen(true)}
              onBlur={() => setOpen(false)}
              onKeyDown={handleKeyDown}
            />
            {open && (
              <ul className="search-results">
                {matches.length === 0 ? (
                  <li className="search-empty">No matching clients</li>
                ) : (
                  matches.map((c, i) => (
                    <li
                      key={c.id}
                      ref={i === activeIndex ? (el) => el?.scrollIntoView({ block: 'nearest' }) : null}
                      className={i === activeIndex ? 'active' : ''}
                      // mousedown fires before the input's blur closes the list
                      onMouseDown={(e) => {
                        e.preventDefault();
                        pickClient(c);
                      }}
                      onMouseEnter={() => setActiveIndex(i)}
                    >
                      <span className="cell-primary">{c.firstName} {c.lastName}</span>
                      <span className="cell-sub">{c.email}</span>
                    </li>
                  ))
                )}
              </ul>
            )}
          </div>
        </div>

        {!selectedClientId ? (
          <div className="empty-state">
            <Search size={32} />
            <h4>Choose a client to inspect payments</h4>
            <p>All activation and renewal payments are recorded with client_id = user_id.</p>
          </div>
        ) : loading ? (
          <div className="empty-state"><p>Loading payment history…</p></div>
        ) : clientPayments?.length === 0 ? (
          <div className="empty-state">
            <CreditCard size={32} />
            <h4>No payments recorded yet</h4>
            <p>Activate a subscription for this client to record their first payment.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Paid On</th>
                  <th>Due Date</th>
                  <th>Amount</th>
                  <th>Status</th>
                  <th>Method / Ref</th>
                  <th>Days Late</th>
                  <th>Recorded By</th>
                </tr>
              </thead>
              <tbody>
                {clientPayments.map((p) => (
                  <tr key={p.id}>
                    <td className="cell-primary">{p.paidOn || '—'}</td>
                    <td>{p.dueDate}</td>
                    <td style={{ fontWeight: 700 }}>{formatMoney(p.amount)}</td>
                    <td><span className={`badge badge-${p.status.toLowerCase()}`}>{p.status}</span></td>
                    <td>
                      <span className="badge badge-muted">{p.method}</span>
                      {p.transactionRef && <span className="cell-sub mono">{p.transactionRef}</span>}
                    </td>
                    <td>
                      {p.daysLate > 0 ? (
                        <span className="badge badge-warn">{p.daysLate}d late</span>
                      ) : (
                        <span className="badge badge-active">On time</span>
                      )}
                    </td>
                    <td className="cell-sub">{p.updatedBy}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </motion.div>

      <motion.div className="card" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.05 }}>
        <div className="card-header">
          <div>
            <h3 className="h-alert">Late Payments Report</h3>
            <p>Payments settled after their due date</p>
          </div>
          <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
            <input
              type="date"
              className="input"
              style={{ width: 'auto', padding: '7px 10px' }}
              value={fromDate}
              onChange={(e) => onChangeRange(e.target.value, toDate)}
            />
            <span className="cell-sub">to</span>
            <input
              type="date"
              className="input"
              style={{ width: 'auto', padding: '7px 10px' }}
              value={toDate}
              onChange={(e) => onChangeRange(fromDate, e.target.value)}
            />
          </div>
        </div>

        {latePayments.length === 0 ? (
          <div className="empty-state">
            <CreditCard size={32} />
            <h4>No late payments in this range</h4>
            <p>Great news — all recorded payments between {fromDate} and {toDate} were on time.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Client</th>
                  <th>Amount</th>
                  <th>Due Date</th>
                  <th>Paid On</th>
                  <th>Days Late</th>
                  <th>Method</th>
                  <th>Updated By</th>
                </tr>
              </thead>
              <tbody>
                {latePayments.map((p) => (
                  <tr key={p.id}>
                    <td className="cell-primary">{p.clientName}</td>
                    <td style={{ fontWeight: 700 }}>{formatMoney(p.amount)}</td>
                    <td>{p.dueDate}</td>
                    <td>{p.paidOn}</td>
                    <td><span className="badge badge-warn">{p.daysLate} days late</span></td>
                    <td><span className="badge badge-muted">{p.method}</span></td>
                    <td className="cell-sub">{p.updatedBy}</td>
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
