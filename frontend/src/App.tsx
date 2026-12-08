import { Navigate, NavLink, Outlet, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import { CheckInPage } from './pages/CheckInPage';
import { EventDetailPage } from './pages/EventDetailPage';
import { EventListPage } from './pages/EventListPage';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { ReservationPage } from './pages/ReservationPage';

function AppShell() {
  const { user, ready, logout } = useAuth();
  const lastReservationId = localStorage.getItem('ticketrush_last_reservation');
  const canCheckIn = user?.roles.some((role) => role === 'ORGANIZER' || role === 'ADMIN');

  return (
    <div className="app-shell">
      <header className="topbar">
        <NavLink className="brand" to="/">TicketRush<span>Live</span></NavLink>
        <nav className="nav-links" aria-label="Main navigation">
          <NavLink to="/">Events</NavLink>
          {lastReservationId && <NavLink to={`/reservations/${lastReservationId}`}>My reservation</NavLink>}
          {canCheckIn && <NavLink to="/check-in">Check in</NavLink>}
        </nav>
        <div className="auth-actions">
          {!ready && <span className="muted">Restoring session...</span>}
          {ready && !user && <>
            <NavLink className="button button-quiet" to="/login">Log in</NavLink>
            <NavLink className="button" to="/register">Create account</NavLink>
          </>}
          {user && <>
            <span className="user-label">{user.email}</span>
            <button className="button button-quiet" type="button" onClick={() => void logout()}>Log out</button>
          </>}
        </div>
      </header>
      <main><Outlet /></main>
    </div>
  );
}

function RequireRole({ children, roles }: { children: React.ReactNode; roles?: string[] }) {
  const { user, ready } = useAuth();
  if (!ready) {
    return <div className="page-state">Restoring your session...</div>;
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  if (roles && !user.roles.some((role) => roles.includes(role))) {
    return <Navigate to="/" replace />;
  }
  return <>{children}</>;
}

export function App() {
  return (
    <Routes>
      <Route element={<AppShell />}>
        <Route index element={<EventListPage />} />
        <Route path="events/:eventId" element={<EventDetailPage />} />
        <Route path="reservations/:reservationId" element={<RequireRole><ReservationPage /></RequireRole>} />
        <Route path="check-in" element={<RequireRole roles={['ORGANIZER', 'ADMIN']}><CheckInPage /></RequireRole>} />
        <Route path="login" element={<LoginPage />} />
        <Route path="register" element={<RegisterPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
