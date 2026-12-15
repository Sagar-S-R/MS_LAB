import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';

type AuthResponse = {
  accessToken: string;
  userId: number;
  email: string;
  name: string;
};

type EventItem = {
  id: number;
  title: string;
  description: string;
  category: string;
};

type ShowItem = {
  id: number;
  eventId: number;
  venue: string;
  startsAt: string;
};

type Seat = {
  id: number;
  seatNumber: string;
  status: string;
  available: boolean;
};

type Booking = {
  id: string;
  showId: number;
  seatIds: number[];
  status: 'CONFIRMED' | 'PENDING_SEAT_CHECK';
  createdAt: string;
};

type NotificationItem = {
  bookingId: string;
  message: string;
  createdAt: string;
};

async function api<T>(path: string, token?: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  if (init?.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`/api${path}`, { ...init, headers });
  const text = await response.text();
  const payload: unknown = text ? JSON.parse(text) : undefined;
  if (!response.ok) {
    const message = typeof payload === 'object' && payload !== null && 'error' in payload
      ? String(payload.error)
      : `Request failed (${response.status})`;
    throw new Error(message);
  }
  return payload as T;
}

function App() {
  const [token, setToken] = useState(() => localStorage.getItem('ticketapp.token') ?? '');
  const [authMode, setAuthMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [name, setName] = useState('');
  const [userName, setUserName] = useState('');
  const [events, setEvents] = useState<EventItem[]>([]);
  const [shows, setShows] = useState<ShowItem[]>([]);
  const [seats, setSeats] = useState<Seat[]>([]);
  const [bookings, setBookings] = useState<Booking[]>([]);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [selectedEvent, setSelectedEvent] = useState<EventItem | null>(null);
  const [selectedShow, setSelectedShow] = useState<ShowItem | null>(null);
  const [selectedSeatIds, setSelectedSeatIds] = useState<number[]>([]);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);

  async function refreshAccount(currentToken = token) {
    const [myBookings, myNotifications] = await Promise.all([
      api<Booking[]>('/bookings/me', currentToken),
      api<NotificationItem[]>('/notifications/me', currentToken),
    ]);
    setBookings(myBookings);
    setNotifications(myNotifications);
  }

  useEffect(() => {
    if (!token) return;
    let active = true;
    Promise.all([
      api<EventItem[]>('/events', token),
      api<Booking[]>('/bookings/me', token),
      api<NotificationItem[]>('/notifications/me', token),
    ]).then(([eventList, myBookings, myNotifications]) => {
      if (!active) return;
      setEvents(eventList);
      setBookings(myBookings);
      setNotifications(myNotifications);
    }).catch((cause: unknown) => {
      if (active) setError(cause instanceof Error ? cause.message : 'Could not load your account');
    });
    return () => {
      active = false;
    };
  }, [token]);

  async function submitAuth(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError('');
    setNotice('');
    try {
      const path = authMode === 'login' ? '/auth/login' : '/auth/register';
      const body = authMode === 'login'
        ? { email, password }
        : { email, password, name };
      const result = await api<AuthResponse>(path, undefined, {
        method: 'POST',
        body: JSON.stringify(body),
      });
      localStorage.setItem('ticketapp.token', result.accessToken);
      setUserName(result.name);
      setToken(result.accessToken);
      setPassword('');
      setNotice(`Welcome${result.name ? `, ${result.name}` : ''}!`);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Authentication failed');
    } finally {
      setBusy(false);
    }
  }

  async function chooseEvent(item: EventItem) {
    setSelectedEvent(item);
    setSelectedShow(null);
    setSeats([]);
    setSelectedSeatIds([]);
    setError('');
    try {
      setShows(await api<ShowItem[]>(`/events/${item.id}/shows`, token));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not load shows');
    }
  }

  async function chooseShow(item: ShowItem) {
    setSelectedShow(item);
    setSelectedSeatIds([]);
    setError('');
    try {
      setSeats(await api<Seat[]>(`/shows/${item.id}/seats`, token));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not load seats');
    }
  }

  function toggleSeat(seat: Seat) {
    if (!seat.available) return;
    setSelectedSeatIds((current) => current.includes(seat.id)
      ? current.filter((id) => id !== seat.id)
      : [...current, seat.id]);
  }

  async function bookSeats() {
    if (!selectedShow || selectedSeatIds.length === 0) return;
    setBusy(true);
    setError('');
    setNotice('');
    try {
      const booking = await api<Booking>('/bookings', token, {
        method: 'POST',
        body: JSON.stringify({ showId: selectedShow.id, seatIds: selectedSeatIds }),
      });
      setNotice(booking.status === 'CONFIRMED'
        ? `Booking confirmed: ${booking.id}`
        : `Booking ${booking.id} is pending a seat availability check.`);
      setSelectedSeatIds([]);
      setSeats(await api<Seat[]>(`/shows/${selectedShow.id}/seats`, token));
      await refreshAccount();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not create booking');
    } finally {
      setBusy(false);
    }
  }

  function logout() {
    localStorage.removeItem('ticketapp.token');
    setToken('');
    setUserName('');
    setEvents([]);
    setBookings([]);
    setNotifications([]);
    setSelectedEvent(null);
    setSelectedShow(null);
    setError('');
    setNotice('You are signed out.');
  }

  return (
    <main className="page-shell">
      <header className="topbar">
        <a className="brand" href="#" onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}>
          <span className="brand-mark">T</span>
          <span>ticket<span className="brand-accent">app</span></span>
        </a>
        <div className="topbar-right">
          <span className="topbar-caption">Live shows. One easy booking.</span>
          {token && <button className="button button-outline button-small" onClick={logout}>Sign out</button>}
        </div>
      </header>

      <section className="hero">
        <div className="hero-copy">
          <span className="eyebrow">YOUR NEXT NIGHT OUT</span>
          <h1>Make room for<br /><span>something great.</span></h1>
          <p>Find your event, pick your seats, and get on with the good part.</p>
        </div>
        <div className="hero-orbit orbit-one" />
        <div className="hero-orbit orbit-two" />
        <div className="hero-ticket" aria-hidden="true">
          <span className="ticket-label">ADMIT ONE</span>
          <strong>GOOD<br />TIMES</strong>
          <span className="ticket-dots">✦ &nbsp; ✦ &nbsp; ✦</span>
          <span className="ticket-code">TKT · 001</span>
        </div>
      </section>

      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {notice && <div className="alert alert-success" role="status">{notice}</div>}

      {!token ? (
        <section className="auth-card">
          <div className="auth-heading">
            <span className="eyebrow">GET STARTED</span>
            <h2>{authMode === 'login' ? 'Welcome back' : 'Create your account'}</h2>
            <p>{authMode === 'login' ? 'Sign in to find and book your next show.' : 'A great night out is just a few details away.'}</p>
          </div>
          <form onSubmit={submitAuth} className="auth-form">
            {authMode === 'register' && (
              <label>
                Your name
                <input value={name} onChange={(event) => setName(event.target.value)} autoComplete="name" required maxLength={120} />
              </label>
            )}
            <label>
              Email address
              <input type="email" value={email} onChange={(event) => setEmail(event.target.value)} autoComplete="email" required />
            </label>
            <label>
              Password
              <input type="password" value={password} onChange={(event) => setPassword(event.target.value)} autoComplete={authMode === 'login' ? 'current-password' : 'new-password'} minLength={8} required />
            </label>
            <button className="button button-primary auth-submit" disabled={busy}>
              {busy ? 'Please wait…' : authMode === 'login' ? 'Sign in' : 'Create account'}
            </button>
          </form>
          <p className="auth-switch">
            {authMode === 'login' ? 'New around here?' : 'Already have an account?'}
            {' '}
            <button className="text-button" onClick={() => setAuthMode(authMode === 'login' ? 'register' : 'login')}>
              {authMode === 'login' ? 'Create account' : 'Sign in'}
            </button>
          </p>
        </section>
      ) : (
        <>
          <div className="welcome-row">
            <div>
              <span className="eyebrow">PICK YOUR EXPERIENCE</span>
              <h2>Hey{userName ? `, ${userName}` : ''}. What sounds good?</h2>
            </div>
            <button className="button button-outline" onClick={() => refreshAccount().catch((cause: unknown) => setError(cause instanceof Error ? cause.message : 'Could not refresh'))}>
              Refresh bookings & notifications
            </button>
          </div>

          <section className="event-grid" aria-label="Events">
            {events.map((item) => (
              <button
                className={`event-card${selectedEvent?.id === item.id ? ' event-card-selected' : ''}`}
                key={item.id}
                onClick={() => chooseEvent(item)}
              >
                <span className={`event-art event-art-${item.id % 3}`}>
                  <span className="event-art-symbol">{item.category.toLowerCase().includes('comedy') ? '☻' : '♫'}</span>
                  <span className="event-category">{item.category}</span>
                </span>
                <span className="event-info">
                  <strong>{item.title}</strong>
                  <span>{item.description}</span>
                </span>
                <span className="event-arrow" aria-hidden="true">↗</span>
              </button>
            ))}
            {events.length === 0 && <p className="empty-state">No events are listed right now. Try refreshing in a moment.</p>}
          </section>

          {selectedEvent && (
            <section className="selection-panel">
              <div className="section-title">
                <div>
                  <span className="eyebrow">THE LINEUP</span>
                  <h2>{selectedEvent.title}</h2>
                </div>
                <span className="selection-step">01 / 02</span>
              </div>
              {shows.length === 0 ? <p className="empty-state">No shows are available for this event.</p> : (
                <div className="show-list">
                  {shows.map((show) => (
                    <button className={`show-card${selectedShow?.id === show.id ? ' show-card-selected' : ''}`} key={show.id} onClick={() => chooseShow(show)}>
                      <span className="show-date">{new Date(show.startsAt).toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}</span>
                      <span className="show-detail"><strong>{show.venue}</strong><span>{new Date(show.startsAt).toLocaleString()}</span></span>
                      <span className="show-chevron">→</span>
                    </button>
                  ))}
                </div>
              )}
            </section>
          )}

          {selectedShow && (
            <section className="selection-panel seat-panel">
              <div className="section-title">
                <div>
                  <span className="eyebrow">CHOOSE YOUR SEATS</span>
                  <h2>{selectedShow.venue}</h2>
                  <p>{new Date(selectedShow.startsAt).toLocaleString()}</p>
                </div>
                <span className="selection-step">02 / 02</span>
              </div>
              <div className="screen">STAGE / SCREEN</div>
              <div className="seat-grid">
                {seats.map((seat) => (
                  <button
                    key={seat.id}
                    className={`seat${seat.available ? '' : ' seat-unavailable'}${selectedSeatIds.includes(seat.id) ? ' seat-selected' : ''}`}
                    disabled={!seat.available}
                    aria-label={`${seat.seatNumber}, ${seat.available ? 'available' : seat.status.toLowerCase()}`}
                    onClick={() => toggleSeat(seat)}
                  >
                    {seat.seatNumber}
                  </button>
                ))}
              </div>
              <div className="seat-footer">
                <div className="seat-legend">
                  <span><i className="legend-dot" /> Available</span>
                  <span><i className="legend-dot legend-selected" /> Selected</span>
                  <span><i className="legend-dot legend-unavailable" /> Taken</span>
                </div>
                <button className="button button-primary" disabled={busy || selectedSeatIds.length === 0} onClick={bookSeats}>
                  {busy ? 'Booking…' : `Book ${selectedSeatIds.length || ''} seat${selectedSeatIds.length === 1 ? '' : 's'}`}
                </button>
              </div>
            </section>
          )}

          <div className="account-grid">
            <section className="account-panel">
              <div className="section-title compact">
                <div><span className="eyebrow">YOUR PLANS</span><h2>My bookings</h2></div>
                <span className="count-pill">{bookings.length}</span>
              </div>
              {bookings.length === 0 ? <p className="empty-state">Your next great night out starts above.</p> : (
                <ul className="record-list">
                  {bookings.map((booking) => (
                    <li key={booking.id}>
                      <span className="record-icon">T</span>
                      <span className="record-main"><strong>{booking.status.replaceAll('_', ' ')}</strong><small>{booking.seatIds.length} seat(s) · Show {booking.showId}</small></span>
                      <span className="record-time">{new Date(booking.createdAt).toLocaleDateString()}</span>
                    </li>
                  ))}
                </ul>
              )}
            </section>
            <section className="account-panel">
              <div className="section-title compact">
                <div><span className="eyebrow">GOOD NEWS</span><h2>Notifications</h2></div>
                <span className="count-pill">{notifications.length}</span>
              </div>
              {notifications.length === 0 ? <p className="empty-state">Booking updates will show up here.</p> : (
                <ul className="record-list">
                  {notifications.map((item) => (
                    <li key={item.bookingId}>
                      <span className="record-icon notification-icon">✦</span>
                      <span className="record-main"><strong>{item.message}</strong><small>Booking {item.bookingId.slice(0, 8)}</small></span>
                      <span className="record-time">{new Date(item.createdAt).toLocaleDateString()}</span>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>
        </>
      )}

      <footer className="footer">
        <span>ticketapp</span>
        <span>Make a night of it.</span>
      </footer>
    </main>
  );
}

export default App;
