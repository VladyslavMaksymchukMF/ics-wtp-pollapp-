import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { isAuthenticated, clearCredentials, getCurrentUser } from '../api/auth';

export default function Navbar() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);

  if (!isAuthenticated()) return null;

  const user = getCurrentUser();

  const handleLogout = () => {
    clearCredentials();
    navigate('/login');
  };

  return (
    <nav className="navbar navbar-expand-md navbar-dark bg-primary">
      <div className="container">
        <Link className="navbar-brand fw-bold" to="/">PollApp</Link>

        <button
          className="navbar-toggler"
          type="button"
          aria-expanded={open}
          aria-label="Toggle navigation"
          onClick={() => setOpen((o) => !o)}
        >
          <span className="navbar-toggler-icon" />
        </button>

        <div className={`collapse navbar-collapse${open ? ' show' : ''}`}>
          <ul className="navbar-nav ms-auto align-items-md-center gap-md-2">
            <li className="nav-item">
              <span className="nav-link text-white-50">
                <small>{user.username}</small>
              </span>
            </li>
            <li className="nav-item">
              <Link className="nav-link" to="/polls/new" onClick={() => setOpen(false)}>
                Create Poll
              </Link>
            </li>
            <li className="nav-item">
              <Link className="nav-link" to="/profile" onClick={() => setOpen(false)}>
                Profile
              </Link>
            </li>
            <li className="nav-item">
              <button
                className="btn btn-outline-light btn-sm mt-1 mt-md-0"
                onClick={handleLogout}
              >
                Logout
              </button>
            </li>
          </ul>
        </div>
      </div>
    </nav>
  );
}
