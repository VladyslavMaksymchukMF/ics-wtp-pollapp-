import { useState, useEffect } from 'react';
import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated, getCurrentUser } from '../api/auth';
import { getUserStats, getPolls, getMyAnsweredPolls } from '../api/polls';

export default function ProfilePage() {
  const navigate = useNavigate();
  const [stats, setStats] = useState(null);
  const [createdPolls, setCreatedPolls] = useState(null);
  const [answeredPolls, setAnsweredPolls] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([getUserStats(), getPolls(), getMyAnsweredPolls()])
      .then(([s, created, answered]) => {
        setStats(s);
        setCreatedPolls(created);
        setAnsweredPolls(answered);
      })
      .catch((err) => {
        if (err.message.includes('Session expired')) navigate('/login');
        else setError(err.message);
      });
  }, []);

  const user = getCurrentUser();
  // auth_encoded can survive a corrupt/missing auth_user entry, so check both.
  if (!isAuthenticated() || !user) return <Navigate to="/login" replace />;
  const loading = !stats && !error;

  return (
    <div className="container py-4">
      <div className="row justify-content-center">
        <div className="col-12 col-md-8 col-lg-6">
          <h2>Profile</h2>

          <div className="card mb-4">
            <div className="card-body">
              <h5 className="card-title mb-0">{user.username}</h5>
              <p className="card-text text-muted mt-1">{user.email}</p>
            </div>
          </div>

          {error && <div className="alert alert-danger">{error}</div>}
          {loading && <p className="text-muted">Loading…</p>}

          {stats && (
            <>
              <h4>Statistics</h4>
              <div className="row g-3 mb-4">
                <div className="col-6">
                  <div className="card text-center border-primary">
                    <div className="card-body py-3">
                      <div style={{ fontSize: 36, fontWeight: 700, color: 'var(--bs-primary)' }}>
                        {stats.createdCount}
                      </div>
                      <div className="text-muted small">Polls created</div>
                    </div>
                  </div>
                </div>
                <div className="col-6">
                  <div className="card text-center border-success">
                    <div className="card-body py-3">
                      <div style={{ fontSize: 36, fontWeight: 700, color: 'var(--bs-success)' }}>
                        {stats.participatedCount}
                      </div>
                      <div className="text-muted small">Polls answered</div>
                    </div>
                  </div>
                </div>
              </div>

              <h5>My Polls</h5>
              <PollList polls={createdPolls} emptyText="You haven't created any polls yet." />

              <h5 className="mt-4">Polls I've Answered</h5>
              <PollList polls={answeredPolls} emptyText="You haven't answered any polls yet." />
            </>
          )}

          <div className="mt-4">
            <Link to="/" className="btn btn-secondary btn-sm">&larr; Back to Dashboard</Link>
          </div>
        </div>
      </div>
    </div>
  );
}

function PollList({ polls, emptyText }) {
  if (!polls) return null;
  if (polls.length === 0) {
    return <p className="text-muted small mb-0">{emptyText}</p>;
  }
  return (
    <ul className="list-group">
      {polls.map((poll) => (
        <li
          key={poll.id}
          className="list-group-item d-flex justify-content-between align-items-center"
        >
          <Link to={`/polls/${poll.id}`} className="text-decoration-none text-truncate me-2">
            {poll.title}
          </Link>
          {poll.finished && <span className="badge bg-secondary flex-shrink-0">Finished</span>}
        </li>
      ))}
    </ul>
  );
}