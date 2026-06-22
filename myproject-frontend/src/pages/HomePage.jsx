import { useState, useEffect } from 'react';
import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated, clearCredentials, getCurrentUser } from '../api/auth';
import { getPolls, getInvitedPolls } from '../api/polls';

function PollTable({ polls }) {
  if (polls.length === 0) return null;
  return (
    <table className="table table-striped">
      <thead>
        <tr>
          <th>Title</th>
          <th>Questions</th>
          <th>Due date</th>
          <th>Status</th>
        </tr>
      </thead>
      <tbody>
        {polls.map((poll) => (
          <tr key={poll.id}>
            <td>
              <Link to={`/polls/${poll.id}`}><strong>{poll.title}</strong></Link>
              {poll.description && (
                <div className="text-muted" style={{ fontSize: 12 }}>{poll.description}</div>
              )}
            </td>
            <td>{poll.questions.length}</td>
            <td>{poll.dueDate ? poll.dueDate.slice(0, 10) : '—'}</td>
            <td>
              <span className={`label label-${poll.finished ? 'default' : 'success'}`}>
                {poll.finished ? 'Finished' : 'Active'}
              </span>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

export default function HomePage() {
  const navigate = useNavigate();
  const [myPolls, setMyPolls] = useState([]);
  const [invitedPolls, setInvitedPolls] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  if (!isAuthenticated()) return <Navigate to="/login" replace />;

  const user = getCurrentUser();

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

  const handleLogout = () => {
    clearCredentials();
    navigate('/login');
  };

  return (
    <div className="container" style={{ marginTop: 40 }}>
      <div className="jumbotron">
        <h1>Welcome, {user.username}!</h1>
        <p>Email: {user.email} &nbsp;|&nbsp; Role: {user.role}</p>
        <Link to="/polls/new" className="btn btn-primary" style={{ marginRight: 8 }}>
          Create Poll
        </Link>
        <button className="btn btn-default" onClick={handleLogout}>Logout</button>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      {loading ? (
        <p>Loading…</p>
      ) : (
        <>
          <h3>My Polls</h3>
          {myPolls.length === 0 ? (
            <p className="text-muted">
              You have no polls yet. <Link to="/polls/new">Create one!</Link>
            </p>
          ) : (
            <PollTable polls={myPolls} />
          )}

          <h3 style={{ marginTop: 32 }}>Polls I'm Invited To</h3>
          {invitedPolls.length === 0 ? (
            <p className="text-muted">You haven't been invited to any polls yet.</p>
          ) : (
            <PollTable polls={invitedPolls} />
          )}
        </>
      )}
    </div>
  );
}