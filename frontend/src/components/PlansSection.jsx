import { motion } from 'framer-motion';
import { Archive, Percent, Plus, Tag } from 'lucide-react';
import { formatMoney } from '../services/api';

export function PlansSection({ plans, canManage, onOpenCreate, onOpenDiscount, onRetire }) {
  return (
    <div>
      <div className="toolbar">
        <div>
          <h3 className="h-good" style={{ margin: 0, fontSize: 16 }}>Active Membership Plans</h3>
          <p className="cell-sub">
            {canManage
              ? 'Create plans, schedule discounts, or retire plans without losing history.'
              : 'Read-only view for Operations staff. Contact an Admin to change pricing.'}
          </p>
        </div>
        {canManage && (
          <button className="btn btn-primary" onClick={onOpenCreate}>
            <Plus size={16} />
            Create Plan
          </button>
        )}
      </div>

      {plans.length === 0 ? (
        <div className="card">
          <div className="empty-state">
            <Tag size={36} />
            <h4>No active plans yet</h4>
            <p>{canManage ? 'Create your first membership plan to start activating clients.' : 'Ask an Admin to add membership plans.'}</p>
          </div>
        </div>
      ) : (
        <div className="plan-grid">
          {plans.map((p, idx) => {
            const hasDiscount = Number(p.effectivePrice) < Number(p.price);
            return (
              <motion.div
                key={p.id}
                className="plan-card"
                initial={{ opacity: 0, y: 14 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ delay: idx * 0.05, duration: 0.3 }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10 }}>
                  <div>
                    <h4 style={{ margin: 0, fontSize: 17, letterSpacing: '-0.02em' }}>{p.name}</h4>
                    <span className="cell-sub">{p.durationMonths} month{p.durationMonths > 1 ? 's' : ''}</span>
                  </div>
                  {hasDiscount ? (
                    <span className="badge badge-active">-{Number(p.discountPercent)}% OFF</span>
                  ) : (
                    <span className="badge badge-muted">Standard</span>
                  )}
                </div>

                <p style={{ margin: 0, fontSize: 13.5, color: 'var(--ink-2)', minHeight: 38 }}>
                  {p.description || 'No description provided.'}
                </p>

                <div className="plan-price-row">
                  <span className="plan-price">{formatMoney(p.effectivePrice)}</span>
                  {hasDiscount && <span className="plan-strike">{formatMoney(p.price)}</span>}
                </div>

                {(p.discountStart || p.discountEnd) && Number(p.discountPercent) > 0 && (
                  <span className="cell-sub">
                    Discount window: {p.discountStart || 'Anytime'} → {p.discountEnd || 'Open-ended'}
                  </span>
                )}

                {canManage && (
                  <div className="plan-actions">
                    <button className="btn btn-secondary btn-sm" style={{ flex: 1 }} onClick={() => onOpenDiscount(p)}>
                      <Percent size={14} />
                      Discount
                    </button>
                    <button className="btn btn-danger btn-sm" onClick={() => onRetire(p)}>
                      <Archive size={14} />
                      Retire
                    </button>
                  </div>
                )}
              </motion.div>
            );
          })}
        </div>
      )}
    </div>
  );
}
