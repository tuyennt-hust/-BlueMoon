import { useEffect, useRef, useState } from 'react';

export function useAuthRequest(fallbackSeconds = 30) {
  const inFlight = useRef(false);
  const retryAt = useRef(0);
  const [isPending, setPending] = useState(false);
  const [cooldown, setCooldown] = useState(null);

  useEffect(() => {
    if (!cooldown?.seconds) return undefined;
    // Split very long delays into chunks within the browser timer limit.
    let timer;
    const release = () => {
      const remaining = retryAt.current - Date.now();
      if (remaining > 0) {
        timer = setTimeout(release, Math.min(remaining, 2147483647));
      } else {
        setCooldown(null);
      }
    };
    release();
    return () => clearTimeout(timer);
  }, [cooldown]);

  const run = async (action) => {
    if (inFlight.current || Date.now() < retryAt.current) return;
    inFlight.current = true;
    setCooldown(null);
    setPending(true);
    try {
      await action();
    } finally {
      inFlight.current = false;
      setPending(false);
    }
  };

  const handleRateLimit = (response) => {
    if (response.status !== 429) return false;
    const header = response.headers?.get('Retry-After')?.trim();
    const now = Date.now();
    let seconds = fallbackSeconds;
    if (header) {
      const delay = /^\d+$/.test(header) ? Number(header) : (Date.parse(header) - now) / 1000;
      if (Number.isFinite(delay)) seconds = Math.max(0, Math.ceil(delay));
    }
    retryAt.current = now + seconds * 1000;
    setCooldown({ seconds });
    return true;
  };

  return {
    run,
    handleRateLimit,
    isPending,
    isBlocked: isPending || Boolean(cooldown?.seconds),
    rateLimitMessage: cooldown
      ? `Bạn đã gửi quá nhiều yêu cầu. ${cooldown.seconds ? `Vui lòng thử lại sau ${cooldown.seconds} giây.` : 'Vui lòng thử lại.'}`
      : '',
  };
}
