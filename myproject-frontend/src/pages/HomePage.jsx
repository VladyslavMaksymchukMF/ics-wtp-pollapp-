import { useState, useEffect } from 'react';
import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated } from '../api/auth';
import { getPolls, getInvitedPolls } from '../api/polls';

function PollCard({ poll, variant }) {
  return (
    <div className="col-12 col-md-6 col-lg-4">
      <div className={`card h-100 shadow-sm border-${variant}`}>
        <div className="card-body d-flex flex-column">
          <div className="d-flex justify-content-between align-items-start mb-1">
            <h6 className="card-title mb-0">
              <Link to={`/polls/${poll.id}`} className="text-decoration-none stretched-link">
                {poll.title}
              </Link>
            </h6>
            <span className={`badge ms-2 flex-shrink-0 ${poll.finished ? 'bg-secondary' : 'bg-success'}`}>
              {poll.finished ? 'Finished' : 'Active'}
            </span>
          </div>
          {poll.description && (
            <p className="card-text text-muted small mb-2">{poll.description}</p>
          )}
          <div className="mt-auto d-flex gap-3 text-muted small">
            <span>{poll.questions.length} question{poll.questions.length !== 1 ? 's' : ''}</span>
            {poll.dueDate && <span>Due: {poll.dueDate.slice(0, 10)}</span>}
          </div>
        </div>
      </div>
    </div>
  );
}

function EmptySection({ message, link, linkText }) {
  return (
    <p className="text-muted">
      {message}{link && <> <Link to={link}>{linkText}</Link></>}
    </p>
  );
}

export default function HomePage() {
  const navigate = useNavigate();
  const [myPolls, setMyPolls] = useState([]);
  const [invitedPolls, setInvitedPolls] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  if (!isAuthenticated()) return <Navigate to="/login" replace />;

  useEffect(() => {
    Promise.all([getPolls(), getInvitedPolls()])
      .then(([mine, invited]) => {
        setMyPolls(mine);
        setInvitedPolls(invited);
      })
      .catch((err) => {
        if (err.message.includes('Session expired')) navigate('/login');
        else setError(err.message);
      })
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="container py-4">
      {error && <div className="alert alert-danger">{error}</div>}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-primary" role="status">
            <span className="visually-hidden">Loading…</span>
          </div>
        </div>
      ) : (
        <>
          <section className="mb-5">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h3 className="mb-0">My Polls</h3>
              <Link to="/polls/new" className="btn btn-primary btn-sm">+ New Poll</Link>
            </div>
            {myPolls.length === 0 ? (
              <EmptySection message="You have no polls yet." link="/polls/new" linkText="Create one!" />
            ) : (
              <div className="row g-3">
                {myPolls.map((poll) => <PollCard key={poll.id} poll={poll} variant="primary" />)}
              </div>
            )}
          </section>

          <section>
            <h3 className="mb-3">Polls I&apos;m Invited To</h3>
            {invitedPolls.length === 0 ? (
              <EmptySection message="You haven't been invited to any polls yet." />
            ) : (
              <div className="row g-3">
                {invitedPolls.map((poll) => <PollCard key={poll.id} poll={poll} variant="info" />)}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
