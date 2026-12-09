import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';

const API_BASE_URL = (process.env.REACT_APP_API_BASE_URL || 'http://localhost:9090').replace(/\/+$/, '');
const EMPTY_INBOX = { unreadNotifications: [], readNotifications: [], unreadCount: 0 };
const ACTIONS = {
  markAll: { method: 'POST', path: '/mark-as-read' },
  markOne: { method: 'PUT', path: '/mark-as-read' },
  delete: { method: 'DELETE', path: '/delete' },
};

// The admin layout remounts on route changes. Only IDs are kept across mounts.
let knownToken = null;
const knownIds = new Set();

function readToken() {
  return localStorage.getItem('token');
}

function request(path, token, signal, method = 'GET') {
  return fetch(`${API_BASE_URL}/api/notifications${path}`, {
    method,
    headers: { Authorization: `Bearer ${token}` },
    signal,
  });
}

function isNotification(notification) {
  return notification && Number.isSafeInteger(notification.id) && notification.id > 0 &&
    typeof notification.message === 'string' && typeof notification.read === 'boolean' &&
    typeof notification.createdAt === 'string' &&
    (notification.linkHeader == null || typeof notification.linkHeader === 'string') &&
    (notification.linkAPI == null || typeof notification.linkAPI === 'string');
}

function isInbox(inbox) {
  return inbox && Array.isArray(inbox.unreadNotifications) && Array.isArray(inbox.readNotifications) &&
    inbox.unreadCount === inbox.unreadNotifications.length &&
    inbox.unreadNotifications.every(isNotification) && inbox.readNotifications.every(isNotification);
}

function reportNewUnread(token, inbox, onNewUnread) {
  if (knownToken !== token) {
    knownToken = token;
    knownIds.clear();
  }
  const count = inbox.unreadNotifications.filter(({ id }) => !knownIds.has(id)).length;
  for (const { id } of [...inbox.unreadNotifications, ...inbox.readNotifications]) {
    knownIds.add(id);
  }
  if (count > 0) onNewUnread(count);
}

function applyAction(inbox, action, id) {
  const { unreadNotifications, readNotifications } = inbox;
  if (action === 'delete') {
    const unread = unreadNotifications.filter((item) => item.id !== id);
    return {
      unreadNotifications: unread,
      readNotifications: readNotifications.filter((item) => item.id !== id),
      unreadCount: unread.length,
    };
  }

  const moved = action === 'markAll' ? unreadNotifications : unreadNotifications.filter((item) => item.id === id);
  const unread = action === 'markAll' ? [] : unreadNotifications.filter((item) => item.id !== id);
  const read = [...readNotifications, ...moved.map((item) => ({ ...item, read: true }))];
  read.sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id);
  return { unreadNotifications: unread, readNotifications: read, unreadCount: unread.length };
}

function stopRequests(session) {
  clearInterval(session.interval);
  session.read?.abort();
  session.action?.abort();
  session.read = null;
  session.action = null;
}

export default function useNotificationInbox({ pollInterval, onNewUnread } = {}) {
  const navigate = useNavigate();
  const [token, setToken] = useState(readToken);
  const [view, setView] = useState(null);
  const sessionRef = useRef(null);
  const callbacks = useRef({ navigate, onNewUnread });

  useEffect(() => {
    callbacks.current = { navigate, onNewUnread };
  }, [navigate, onNewUnread]);

  const syncToken = useCallback(() => {
    const currentToken = readToken();
    if (currentToken !== knownToken) {
      knownToken = null;
      knownIds.clear();
    }
    setToken(currentToken);
  }, []);

  useEffect(() => {
    window.addEventListener('storage', syncToken);
    window.addEventListener('focus', syncToken);
    return () => {
      window.removeEventListener('storage', syncToken);
      window.removeEventListener('focus', syncToken);
    };
  }, [syncToken]);

  const isCurrent = useCallback((session) => {
    if (sessionRef.current !== session) return false;
    if (readToken() === session.token) return !session.blocked;
    syncToken();
    return false;
  }, [syncToken]);

  const handleDenied = useCallback((session, status) => {
    if (status !== 401 && status !== 403) return false;
    session.blocked = true;
    stopRequests(session);
    setView({
      token: session.token, inbox: EMPTY_INBOX, loading: false, pending: null,
      error: status === 403 ? 'You do not have access to notifications.' : null,
    });
    if (status === 401) {
      localStorage.removeItem('token');
      syncToken();
      callbacks.current.navigate('/auth/sign-in', { replace: true });
    }
    return true;
  }, [syncToken]);

  const refresh = useCallback(async (session) => {
    if (!session.token || !isCurrent(session) || session.read || session.action) return;
    const controller = new AbortController();
    session.read = controller;
    const acceptsResponse = () => session.read === controller && isCurrent(session);
    try {
      const response = await request('/check', session.token, controller.signal);
      if (!acceptsResponse() || handleDenied(session, response.status)) return;
      if (!response.ok) throw new Error('Inbox request failed');
      const inbox = await response.json();
      if (!acceptsResponse()) return;
      if (!isInbox(inbox)) throw new Error('Invalid inbox');
      setView({ token: session.token, inbox, loading: false, pending: null, error: null });
      const notify = callbacks.current.onNewUnread;
      if (notify) reportNewUnread(session.token, inbox, notify);
    } catch {
      if (acceptsResponse()) {
        setView((current) => ({ ...current, loading: false, error: 'Unable to load notifications.' }));
      }
    } finally {
      if (session.read === controller) session.read = null;
    }
  }, [handleDenied, isCurrent]);

  useEffect(() => {
    const session = { token, blocked: false, read: null, action: null, interval: null };
    sessionRef.current = session;
    setView({ token, inbox: EMPTY_INBOX, loading: Boolean(token), pending: null, error: null });
    if (token) {
      refresh(session);
      if (pollInterval) session.interval = setInterval(() => refresh(session), pollInterval);
    }

    return () => {
      sessionRef.current = null;
      stopRequests(session);
    };
  }, [pollInterval, refresh, token]);

  const mutate = async (action, id) => {
    const session = sessionRef.current;
    if (!session?.token || !isCurrent(session) || session.action) return 'ignored';

    const controller = new AbortController();
    session.action = controller;
    session.read?.abort();
    session.read = null;
    setView((current) => ({ ...current, loading: false, pending: { action, id } }));
    let shouldRefresh = false;
    try {
      const { method, path } = ACTIONS[action];
      const endpoint = id === undefined ? path : `${path}/${id}`;
      const response = await request(endpoint, session.token, controller.signal, method);
      if (!isCurrent(session) || handleDenied(session, response.status)) return 'ignored';
      if (response.status === 404) return 'not-found';
      if (!response.ok) return 'failed';
      setView((current) => ({ ...current, inbox: applyAction(current.inbox, action, id), error: null }));
      shouldRefresh = action === 'markAll';
      return 'success';
    } catch {
      return isCurrent(session) ? 'failed' : 'ignored';
    } finally {
      if (isCurrent(session)) {
        session.action = null;
        setView((current) => ({ ...current, pending: null }));
        if (shouldRefresh) refresh(session);
      }
    }
  };

  // Hide the previous session immediately on a render, even before effect cleanup.
  const storedToken = readToken();
  const visibleView = view?.token === storedToken ? view : null;
  return {
    inbox: visibleView?.inbox || EMPTY_INBOX,
    loading: visibleView?.loading ?? Boolean(storedToken),
    pending: visibleView?.pending,
    error: visibleView?.error,
    mutate,
    syncToken,
  };
}
