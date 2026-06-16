import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated, clearCredentials, getCurrentUser } from '../api/auth';

export default function HomePage() {
  const navigate = useNavigate();

  if (!isAuthenticated()) {
    return <Navigate to="/login" replace />;
  }

  const user = getCurrentUser();

  const handleLogout = () => {
    clearCredentials();
    navigate('/login');
  };

  return (
    <div className="container" style={{ marginTop: 40 }}>
      <div className="jumbotron">
        <h1>Welcome, {user.username}!</h1>
        <p>Email: {user.email} &nbsp;|&nbsp; Role: {user.role}</p>
        <Link to="/polls/new" className="btn btn-primary" style={{ marginRight: 8 }}>Create Poll</Link>
        <button className="btn btn-default" onClick={handleLogout}>Logout</button>
      </div>
    </div>
  );
}
