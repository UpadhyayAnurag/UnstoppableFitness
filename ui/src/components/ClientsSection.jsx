import { useState } from 'react';
import { motion } from 'framer-motion';
import { Ban, CheckCircle2, History, KeyRound, PauseCircle, Plus, Repeat, Search, UserPlus, Users } from 'lucide-react';
import { roleMeta } from '../services/api';
import { ClientDetailsModal } from './ClientDetailsModal';
import { UserAvatar } from './UserAvatar';

export function ClientsSection({
  api,
  currentRole,
  currentUserId,
  users,
  imageVersion = 0,
  onOpenCreateUser,
  onOpenHistory,
  onQuickActivate,
  onQuickRenew,
  onQuickPause,
  onRequestDisable,
  onRequestEnable,
  onRequestResetPassword,
}) {
  const [roleFilter, setRoleFilter] = useState('CLIENT');
  const [query, setQuery] = useState('');
  const [detailsUser, setDetailsUser] = useState(null);
  const isSuperAdmin = currentRole === 'SUPER_ADMIN';

  const availableTabs =
    currentRole === 'OPS'
      ? [{ id: 'CLIENT', label: 'Clients' }]
      : [
          { id: 'CLIENT', label: 'Clients' },
          { id: 'OPS', label: 'Ops' },
          ...(isSuperAdmin ? [{ id: 'ADMIN', label: 'Admins' }] : []),
          { id: 'ALL', label: 'All' },
        ];

  const filtered = users.filter((u) => {
    if (roleFilter !== 'ALL' && u.role !== roleFilter) return false;
    if (!query.trim()) return true;
    const q = query.toLowerCase();
    return (
      `${u.firstName} ${u.lastName}`.toLowerCase().includes(q) ||
      (u.email || '').toLowerCase().includes(q) ||
      (u.phone || '').toLowerCase().includes(q)
    );
  });

  return (
    <div>
      <div className="toolbar">
        <div style={{ display: 'flex', gap: 12, alignItems: 'center', flexWrap: 'wrap', flex: 1 }}>
          {availableTabs.length > 1 && (
            <div className="tabs">
              {availableTabs.map((t) => (
                <button
                  key={t.id}
                  type="button"
                  className={`tab-btn ${roleFilter === t.id ? 'active' : ''}`}
                  onClick={() => setRoleFilter(t.id)}
                >
                  {roleFilter === t.id && (
                    <motion.span layoutId="userFilterPill" className="tab-indicator" transition={{ type: 'spring', stiffness: 450, damping: 32 }} />
                  )}
                  {t.label}
                </button>
              ))}
            </div>
          )}

          <div className="search-box">
            <Search size={16} />
            <input
              className="input"
              placeholder="Search name, email or phone…"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>
        </div>

        <button className="btn btn-primary" onClick={onOpenCreateUser}>
          <UserPlus size={16} />
          {currentRole === 'OPS' ? 'Add Client' : 'Create User'}
        </button>
      </div>

      <motion.div className="card" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }}>
        {filtered.length === 0 ? (
          <div className="empty-state">
            <Users size={36} />
            <h4>No matching users</h4>
            <p>Try adjusting your filter or create a new user account.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Phone</th>
                  <th>Role</th>
                  <th>Status</th>
                  {/* <th>User / Client ID</th> */}
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((u) => {
                  const meta = roleMeta[u.role] || roleMeta.CLIENT;
                  const isEnabled = u.enabled !== false;
                  const canManageTarget =
                    isSuperAdmin &&
                    u.id !== currentUserId &&
                    u.role !== 'SUPER_ADMIN';
                  const showDisable = canManageTarget && isEnabled;
                  const showEnable = canManageTarget && !isEnabled;

                  return (
                    <tr key={u.id} style={isEnabled ? undefined : { opacity: 0.72 }}>
                      <td>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 11 }}>
                          <UserAvatar
                            api={api}
                            userId={u.id}
                            firstName={u.firstName}
                            lastName={u.lastName}
                            hasImage={u.hasImage}
                            variant="thumbnail"
                            size={36}
                            radius={9}
                            refreshKey={imageVersion}
                          />
                          <div>
                            <button type="button" className="cell-primary name-link" onClick={() => setDetailsUser(u)}>
                              {u.firstName} {u.lastName}
                            </button>
                            <span className="cell-sub">{u.email}</span>
                          </div>
                        </div>
                      </td>
                      <td className="mono">{u.phone}</td>
                      <td>
                        <span className={`badge ${meta.badge}`}>{meta.label}</span>
                      </td>
                      <td>
                        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center' }}>
                          <span className={`badge ${isEnabled ? 'badge-active' : 'badge-expired'}`}>
                            {isEnabled ? 'Active' : 'Disabled'}
                          </span>
                          {u.mustChangePassword && (
                            <span className="badge badge-warn" title="User must change password on next login">
                              PW Reset
                            </span>
                          )}
                        </div>
                      </td>
                      {/* <td className="mono" style={{ color: 'var(--ink-3)' }}>{u.id}</td> */}
                      <td>
                        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center' }}>
                          {u.role === 'CLIENT' && (
                            <>
                              <button className="btn btn-secondary btn-sm" onClick={() => onOpenHistory(u)}>
                                <History size={13} /> History
                              </button>
                              {isEnabled && (
                                <>
                                  <button className="btn btn-ghost btn-sm" onClick={() => onQuickActivate(u.id)} title="Activate">
                                    <Plus size={14} /> Activate
                                  </button>
                                  <button className="btn btn-ghost btn-sm" onClick={() => onQuickRenew(u.id)} title="Renew">
                                    <Repeat size={13} /> Renew
                                  </button>
                                  <button className="btn btn-ghost btn-sm" onClick={() => onQuickPause(u.id)} title="Pause">
                                    <PauseCircle size={13} /> Pause
                                  </button>
                                </>
                              )}
                            </>
                          )}
                          {canManageTarget && (
                            <button
                              className="btn btn-secondary btn-sm"
                              onClick={() => onRequestResetPassword(u)}
                              title={`Reset password for ${u.firstName} ${u.lastName}`}
                            >
                              <KeyRound size={13} /> Reset PW
                            </button>
                          )}
                          {showDisable && (
                            <button
                              className="btn btn-danger btn-sm"
                              onClick={() => onRequestDisable(u)}
                              title={`Disable ${u.firstName} ${u.lastName}`}
                            >
                              <Ban size={13} /> Disable
                            </button>
                          )}
                          {showEnable && (
                            <button
                              className="btn btn-success btn-sm"
                              onClick={() => onRequestEnable(u)}
                              title={`Enable ${u.firstName} ${u.lastName}`}
                            >
                              <CheckCircle2 size={13} /> Enable
                            </button>
                          )}
                          {u.role !== 'CLIENT' && !showDisable && !showEnable && (
                            <span className="cell-sub">Staff account</span>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </motion.div>

      <ClientDetailsModal api={api} user={detailsUser} imageVersion={imageVersion} onClose={() => setDetailsUser(null)} />
    </div>
  );
}
