import { useEffect, useState } from 'react';
import { UserRound } from 'lucide-react';
import { Modal } from './Modal';
import { roleMeta } from '../services/api';

const LABELS = {
  // id: 'User / Client ID',
  email: 'Email',
  phone: 'Phone',
  enabled: 'Enabled',
  emergencyContact: 'Emergency Contact',
};
// Shown in the header or as the photo, or never meant for display
const HIDDEN = [
  'id',
  'firstName',
  'lastName',
  'role',
  'photoUrl',
  'hasImage',
  'imageUrl',
  'thumbnailUrl',
  'mustChangePassword',
  'password',
  'passwordHash',
  'token',
];

const toLabel = (key) => LABELS[key] || key.replace(/([A-Z])/g, ' $1').replace(/^./, (c) => c.toUpperCase());

const toText = (value) => {
  if (value === null || value === undefined || value === '') return '—';
  if (typeof value === 'boolean') return value ? 'Yes' : 'No';
  if (typeof value === 'object') return Object.values(value).filter(Boolean).join(', ') || '—';
  return String(value);
};

function Photo({ api, user, name, refreshKey = 0 }) {
  const [src, setSrc] = useState(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    let objectUrl = null;
    setFailed(false);

    if (!user) {
      setSrc(null);
      return undefined;
    }

    if (user.hasImage && api) {
      api
        .fetchUserImageBlobUrl(user.id, 'image')
        .then((url) => {
          if (!active) {
            if (url) URL.revokeObjectURL(url);
            return;
          }
          objectUrl = url;
          setSrc(url);
        })
        .catch(() => {
          if (active) setSrc(null);
        });
    } else if (user.photoUrl) {
      setSrc(user.photoUrl);
    } else {
      setSrc(null);
    }

    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [api, user, refreshKey]);

  return (
    <div className="client-photo">
      {src && !failed ? (
        <img src={src} alt={`Photo of ${name}`} onError={() => setFailed(true)} />
      ) : (
        <UserRound size={56} role="img" aria-label="No photo available" />
      )}
    </div>
  );
}

export function ClientDetailsModal({ api, user, imageVersion = 0, onClose }) {
  if (!user) return <Modal open={false} onClose={onClose} />;

  const meta = roleMeta[user.role] || roleMeta.CLIENT;
  const isEnabled = user.enabled !== false;
  const name = `${user.firstName} ${user.lastName}`;
  // Known fields first (even if empty), then anything else the API sends
  const keys = [...new Set([...Object.keys(LABELS), ...Object.keys(user)])].filter(
    (k) => !HIDDEN.includes(k) && (k !== 'emergencyContact' || user.role === 'CLIENT')
  );

  return (
    <Modal open onClose={onClose} title={user.role === 'CLIENT' ? 'Client Details' : 'User Details'}>
      <div className="client-head">
        <Photo key={user.id} api={api} user={user} name={name} refreshKey={imageVersion} />
        <div>
          <h4>{name}</h4>
          <span className={`badge ${meta.badge}`}>{meta.label}</span>{' '}
          <span className={`badge ${isEnabled ? 'badge-active' : 'badge-expired'}`}>
            {isEnabled ? 'Active' : 'Disabled'}
          </span>
        </div>
      </div>
      <dl className="client-fields">
        {keys.map((k) => (
          <div key={k}>
            <dt>{toLabel(k)}</dt>
            <dd>{toText(user[k])}</dd>
          </div>
        ))}
      </dl>
    </Modal>
  );
}
