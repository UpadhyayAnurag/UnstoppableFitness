import { useEffect, useState } from 'react';

export function UserAvatar({
  api,
  userId,
  firstName = '',
  lastName = '',
  hasImage = false,
  variant = 'thumbnail',
  size = 38,
  radius = 10,
  refreshKey = 0,
}) {
  const [src, setSrc] = useState(null);
  const initials = `${firstName?.[0] || ''}${lastName?.[0] || ''}`.toUpperCase() || 'U';

  useEffect(() => {
    let active = true;
    let objectUrl = null;

    if (!api || !userId || !hasImage) {
      setSrc(null);
      return undefined;
    }

    api
      .fetchUserImageBlobUrl(userId, variant)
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

    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [api, userId, hasImage, variant, refreshKey]);

  const style = {
    width: size,
    height: size,
    borderRadius: radius,
    flexShrink: 0,
    overflow: 'hidden',
    display: 'grid',
    placeItems: 'center',
    fontSize: Math.max(11, Math.round(size * 0.34)),
    fontWeight: 700,
    border: '1px solid var(--border)',
    background: src ? 'var(--surface-subtle)' : 'linear-gradient(135deg, var(--role-accent, var(--primary)), #6366f1)',
    color: '#fff',
  };

  if (src) {
    return (
      <div style={style}>
        <img
          src={src}
          alt={`${firstName} ${lastName}`.trim() || 'User avatar'}
          style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }}
        />
      </div>
    );
  }

  return <div style={style}>{initials}</div>;
}
