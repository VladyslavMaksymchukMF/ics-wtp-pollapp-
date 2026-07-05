import { useState, useEffect } from 'react';
import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated } from '../api/auth';
import { getPolls, getInvitedPolls, getPublicPolls } from '../api/polls';

const PAGE_SIZE = 5;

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
            <div className="d-flex gap-1 flex-shrink-0 ms-2">
              {poll.isPublic && <span className="badge bg-info text-dark">Public</span>}
              <span className={`badge ${poll.finished ? 'bg-secondary' : 'bg-success'}`}>
                {poll.finished ? 'Finished' : 'Active'}
              </span>
            </div>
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

function Pagination({ page, total, onPageChange }) {
  const totalPages = Math.ceil(total / PAGE_SIZE);
  if (totalPages <= 1) return null;
  return (
    <div className="d-flex align-items-center gap-2 mt-3">
      <button
        className="btn btn-outline-secondary btn-sm"
        onClick={() => onPageChange(page - 1)}
        disabled={page === 0}
      >
        Previous
      </button>
      <span className="text-muted small">
        {page + 1} / {totalPages}
      </span>
      <button
        className="btn btn-outline-secondary btn-sm"
        onClick={() => onPageChange(page + 1)}
        disabled={(page + 1) * PAGE_SIZE >= total}
      >
        Next
      </button>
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
  const [publicPolls, setPublicPolls] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [myPage, setMyPage] = useState(0);
  const [invitedPage, setInvitedPage] = useState(0);
  const [publicPage, setPublicPage] = useState(0);

  useEffect(() => {
    Promise.allSettled([getPolls(), getInvitedPolls(), getPublicPolls()])
      .then(([mine, invited, pub]) => {
        if (mine.status === 'fulfilled') setMyPolls(mine.value);
        if (invited.status === 'fulfilled') setInvitedPolls(invited.value);
        if (pub.status === 'fulfilled') setPublicPolls(pub.value);
        const failed = [mine, invited, pub].find((r) => r.status === 'rejected');
        if (failed) {
          if (failed.reason.message.includes('Session expired')) navigate('/login');
          else setError(failed.reason.message);
        }
      })
      .finally(() => setLoading(false));
  }, []);

  if (!isAuthenticated()) return <Navigate to="/login" replace />;

  const myPageItems = myPolls.slice(myPage * PAGE_SIZE, (myPage + 1) * PAGE_SIZE);
  const invitedPageItems = invitedPolls.slice(invitedPage * PAGE_SIZE, (invitedPage + 1) * PAGE_SIZE);
  const publicPageItems = publicPolls.slice(publicPage * PAGE_SIZE, (publicPage + 1) * PAGE_SIZE);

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
              <>
                <div className="row g-3">
                  {myPageItems.map((poll) => <PollCard key={poll.id} poll={poll} variant="primary" />)}
                </div>
                <Pagination page={myPage} total={myPolls.length} onPageChange={setMyPage} />
              </>
            )}
          </section>

          <section className="mb-5">
            <h3 className="mb-3">Polls I&apos;m Invited To</h3>
            {invitedPolls.length === 0 ? (
              <EmptySection message="You haven't been invited to any polls yet." />
            ) : (
              <>
                <div className="row g-3">
                  {invitedPageItems.map((poll) => <PollCard key={poll.id} poll={poll} variant="info" />)}
                </div>
                <Pagination page={invitedPage} total={invitedPolls.length} onPageChange={setInvitedPage} />
              </>
            )}
          </section>

          <section>
            <h3 className="mb-3">Public Polls</h3>
            {publicPolls.length === 0 ? (
              <EmptySection message="No public polls available right now." />
            ) : (
              <>
                <div className="row g-3">
                  {publicPageItems.map((poll) => <PollCard key={poll.id} poll={poll} variant="success" />)}
                </div>
                <Pagination page={publicPage} total={publicPolls.length} onPageChange={setPublicPage} />
              </>
            )}
          </section>
        </>
      )}
    </div>
  );
}
