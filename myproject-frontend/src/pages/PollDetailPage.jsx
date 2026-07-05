import { useState, useEffect } from 'react';
import { useParams, useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated, getCurrentUser } from '../api/auth';
import {
  getPoll, getPollResults, getMyAnswers, getPollAggregates,
  inviteUser, removeInvite, finishPoll, submitAnswers, updatePoll,
} from '../api/polls';

const TYPE_LABEL = { TEXT: 'Text', BOOLEAN: 'Yes / No', NUMERIC: 'Number' };

function formatValue(value, answerType) {
  if (answerType === 'BOOLEAN') return value === 'true' ? 'Yes' : 'No';
  return value;
}

function AnswerInput({ question, value, onChange }) {
  const common = { className: 'form-control', required: true };
  if (question.answerType === 'BOOLEAN') {
    return (
      <select {...common} value={value ?? ''} onChange={(e) => onChange(e.target.value)}>
        <option value="">— select —</option>
        <option value="true">Yes</option>
        <option value="false">No</option>
      </select>
    );
  }
  if (question.answerType === 'NUMERIC') {
    return (
      <input
        type="number"
        {...common}
        value={value ?? ''}
        onChange={(e) => onChange(e.target.value)}
      />
    );
  }
  return (
    <input
      type="text"
      {...common}
      value={value ?? ''}
      onChange={(e) => onChange(e.target.value)}
    />
  );
}

export default function PollDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();

  const currentUser = getCurrentUser();

  const [poll, setPoll] = useState(null);
  const [results, setResults] = useState(null);
  const [aggregates, setAggregates] = useState(null);
  const [myAnswers, setMyAnswers] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [inviteInput, setInviteInput] = useState('');
  const [inviteError, setInviteError] = useState('');
  const [inviteLoading, setInviteLoading] = useState(false);
  const [confirmFinish, setConfirmFinish] = useState(false);

  const [editMode, setEditMode] = useState(false);
  const [editForm, setEditForm] = useState({ title: '', description: '', dueDate: '' });
  const [editError, setEditError] = useState('');
  const [editLoading, setEditLoading] = useState(false);

  const [answerValues, setAnswerValues] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitLoading, setSubmitLoading] = useState(false);

  useEffect(() => {
    const load = async () => {
      if (!currentUser) { navigate('/login'); return; }
      try {
        const pollData = await getPoll(id);
        setPoll(pollData);
        if (pollData.creatorUsername === currentUser.username) {
          setResults(await getPollResults(id));
          setAggregates(await getPollAggregates(id));
        } else {
          setMyAnswers(await getMyAnswers(id));
        }
      } catch (err) {
        if (err.message.includes('Session expired')) navigate('/login');
        else setError(err.message);
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [id]);

  if (!isAuthenticated()) return <Navigate to="/login" replace />;

  const openEdit = () => {
    setEditForm({
      title: poll.title,
      description: poll.description ?? '',
      dueDate: poll.dueDate ? poll.dueDate.slice(0, 10) : '',
    });
    setEditError('');
    setEditMode(true);
  };

  const handleEdit = async (e) => {
    e.preventDefault();
    setEditError('');
    setEditLoading(true);
    try {
      setPoll(await updatePoll(id, editForm));
      setEditMode(false);
    } catch (err) {
      setEditError(err.message);
    } finally {
      setEditLoading(false);
    }
  };

  const handleInvite = async (e) => {
    e.preventDefault();
    setInviteError('');
    setInviteLoading(true);
    try {
      setPoll(await inviteUser(id, inviteInput.trim()));
      setInviteInput('');
    } catch (err) {
      setInviteError(err.message);
    } finally {
      setInviteLoading(false);
    }
  };

  const handleRemoveInvite = async (username) => {
    setInviteError('');
    try {
      setPoll(await removeInvite(id, username));
    } catch (err) {
      setInviteError(err.message);
    }
  };

  const handleFinish = async () => {
    try {
      const [updatedPoll, updatedResults, updatedAggregates] = await Promise.all([
        finishPoll(id),
        getPollResults(id),
        getPollAggregates(id),
      ]);
      setPoll(updatedPoll);
      setResults(updatedResults);
      setAggregates(updatedAggregates);
      setConfirmFinish(false);
    } catch (err) {
      setError(err.message);
    }
  };

  const handleSubmitAnswers = async (e) => {
    e.preventDefault();
    setSubmitError('');
    setSubmitLoading(true);
    try {
      const answers = poll.questions.map((q) => ({
        questionId: q.id,
        value: answerValues[q.id] ?? '',
      }));
      await submitAnswers(id, answers);
      setMyAnswers(await getMyAnswers(id));
    } catch (err) {
      if (err.message.includes('Session expired')) navigate('/login');
      else setSubmitError(err.message);
    } finally {
      setSubmitLoading(false);
    }
  };

  if (loading) return <div className="container mt-4"><p>Loading...</p></div>;

  if (error) {
    return (
      <div className="container mt-4">
        <div className="alert alert-danger">{error}</div>
        <Link to="/" className="btn btn-secondary">Back</Link>
      </div>
    );
  }

  const isCreator = poll.creatorUsername === currentUser.username;
  const isInvited = poll.invitedUsernames.includes(currentUser.username);
  const canParticipate = poll.isPublic || isInvited;
  const hasAnswered = myAnswers !== null && myAnswers.length > 0;

  return (
    <div className="container py-4">
      <div className="row justify-content-center">
      <div className="col-12 col-md-10 col-lg-8">
      <Link to="/" className="btn btn-secondary btn-sm mb-3">&larr; Back</Link>

      {/* Header */}
      <div className="d-flex justify-content-between align-items-start">
        <h2 className="mt-0">{poll.title}</h2>
        <div className="d-flex gap-2">
          {poll.isPublic && <span className="badge bg-info text-dark" style={{ fontSize: 14 }}>Public</span>}
          <span className={`badge ${poll.finished ? 'bg-secondary' : 'bg-success'}`} style={{ fontSize: 14 }}>
            {poll.finished ? 'Finished' : 'Active'}
          </span>
        </div>
      </div>

      {poll.description && <p className="text-muted">{poll.description}</p>}

      <dl className="row">
        <dt className="col-sm-3">Creator</dt><dd className="col-sm-9">{poll.creatorUsername}</dd>
        <dt className="col-sm-3">Due date</dt><dd className="col-sm-9">{poll.dueDate ? poll.dueDate.slice(0, 10) : '—'}</dd>
        <dt className="col-sm-3">Questions</dt><dd className="col-sm-9">{poll.questions.length}</dd>
      </dl>

      {poll.isPublic && (
        <div className="mb-3 d-flex align-items-center gap-2">
          <span className="text-muted small">Public link:</span>
          <code className="small">{window.location.href}</code>
          <button
            className="btn btn-outline-secondary btn-sm"
            onClick={() => navigator.clipboard.writeText(window.location.href)}
          >
            Copy
          </button>
        </div>
      )}

      <hr />

      {/* CREATOR VIEW */}
      {isCreator && (
        <>
          {!poll.finished && (
            <div className="mb-3">
              {!editMode ? (
                <button className="btn btn-outline-secondary btn-sm" onClick={openEdit}>
                  Edit Poll
                </button>
              ) : (
                <form onSubmit={handleEdit} className="border rounded p-3 mb-3" style={{ background: '#f8f9fa' }}>
                  <h5>Edit Poll</h5>
                  {editError && <div className="alert alert-danger py-1">{editError}</div>}
                  <div className="mb-2">
                    <label className="form-label">Title</label>
                    <input
                      className="form-control"
                      value={editForm.title}
                      onChange={(e) => setEditForm({ ...editForm, title: e.target.value })}
                      required
                      maxLength={200}
                    />
                  </div>
                  <div className="mb-2">
                    <label className="form-label">Description</label>
                    <textarea
                      className="form-control"
                      rows={2}
                      value={editForm.description}
                      onChange={(e) => setEditForm({ ...editForm, description: e.target.value })}
                    />
                  </div>
                  <div className="mb-3">
                    <label className="form-label">Due Date</label>
                    <input
                      type="date"
                      className="form-control"
                      value={editForm.dueDate}
                      onChange={(e) => setEditForm({ ...editForm, dueDate: e.target.value })}
                      min={new Date().toISOString().split('T')[0]}
                    />
                  </div>
                  <div className="d-flex gap-2">
                    <button className="btn btn-primary btn-sm" type="submit" disabled={editLoading}>
                      {editLoading ? 'Saving…' : 'Save'}
                    </button>
                    <button type="button" className="btn btn-secondary btn-sm" onClick={() => setEditMode(false)}>
                      Cancel
                    </button>
                  </div>
                </form>
              )}
            </div>
          )}

          <h4>Invited users</h4>
          {inviteError && <div className="alert alert-danger">{inviteError}</div>}

          {poll.invitedUsernames.length === 0 ? (
            <p className="text-muted">No users invited yet.</p>
          ) : (
            <ul className="list-group mb-3">
              {poll.invitedUsernames.map((u) => (
                <li key={u} className="list-group-item d-flex justify-content-between align-items-center">
                  {u}
                  {!poll.finished && (
                    <button className="btn btn-danger btn-sm" onClick={() => handleRemoveInvite(u)}>
                      Remove
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}

          {!poll.finished && (
            <form onSubmit={handleInvite} className="d-flex gap-2 mb-4">
              <input
                className="form-control"
                placeholder="Username to invite"
                value={inviteInput}
                onChange={(e) => setInviteInput(e.target.value)}
                required
                style={{ maxWidth: 260 }}
              />
              <button className="btn btn-outline-primary" type="submit" disabled={inviteLoading}>
                {inviteLoading ? 'Inviting…' : 'Invite'}
              </button>
            </form>
          )}

          {!poll.finished && (
            <div className="mb-4">
              {!confirmFinish ? (
                <button className="btn btn-warning" onClick={() => setConfirmFinish(true)}>
                  Finish Poll
                </button>
              ) : (
                <span>
                  Close this poll?{' '}
                  <button className="btn btn-danger btn-sm" onClick={handleFinish}>Yes, close</button>
                  {' '}
                  <button className="btn btn-secondary btn-sm" onClick={() => setConfirmFinish(false)}>Cancel</button>
                </span>
              )}
            </div>
          )}

          <hr />

          <h4>Results</h4>
          {results && results.length > 0 ? (
            results.map((qr) => (
              <div key={qr.questionId} className="card mb-3">
                <div className="card-header d-flex justify-content-between align-items-center">
                  <strong>{qr.questionText}</strong>
                  <span className="badge bg-info text-dark">
                    {TYPE_LABEL[qr.answerType] ?? qr.answerType}
                  </span>
                </div>
                <div className="card-body p-2">
                  {qr.answers.length === 0 ? (
                    <span className="text-muted">No answers yet.</span>
                  ) : (
                    <table className="table table-sm mb-0">
                      <thead><tr><th>User</th><th>Answer</th></tr></thead>
                      <tbody>
                        {qr.answers.map((a) => (
                          <tr key={a.respondentUsername}>
                            <td>{a.respondentUsername}</td>
                            <td>{formatValue(a.value, qr.answerType)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  )}
                </div>
              </div>
            ))
          ) : (
            <p className="text-muted">No answers submitted yet.</p>
          )}

          {aggregates && aggregates.some(a => a.answerType === 'BOOLEAN' || a.answerType === 'NUMERIC') && (
            <>
              <hr />
              <h4>Aggregated Results</h4>
              {aggregates.map((ag) => {
                if (ag.answerType === 'TEXT') return null;
                return (
                  <div key={ag.questionId} className="card mb-2">
                    <div className="card-body py-2 px-3">
                      <strong>{ag.questionText}</strong>
                      {ag.answerType === 'BOOLEAN' && (
                        <span className="ms-3">
                          <span className="badge bg-success me-1">Yes: {ag.countYes ?? 0}</span>
                          <span className="badge bg-danger">No: {ag.countNo ?? 0}</span>
                        </span>
                      )}
                      {ag.answerType === 'NUMERIC' && (
                        <span className="ms-3 text-muted">
                          Average: <strong>{ag.average != null ? ag.average : '—'}</strong>
                        </span>
                      )}
                    </div>
                  </div>
                );
              })}
            </>
          )}
        </>
      )}

      {/* PARTICIPANT VIEW (invited or public) */}
      {!isCreator && canParticipate && (
        <>
          {hasAnswered ? (
            <>
              <div className="alert alert-success">Your answers have been submitted.</div>
              <h4>Your Answers</h4>
              <ol>
                {poll.questions.map((q) => {
                  const ans = myAnswers.find((a) => a.questionId === q.id);
                  return (
                    <li key={q.id} className="mb-2">
                      <strong>{q.questionText}</strong>
                      <span className="badge bg-info text-dark ms-2">
                        {TYPE_LABEL[q.answerType] ?? q.answerType}
                      </span>
                      <br />
                      {ans ? formatValue(ans.value, q.answerType) : '—'}
                    </li>
                  );
                })}
              </ol>
            </>
          ) : poll.finished ? (
            <div className="alert alert-warning">This poll is closed.</div>
          ) : (
            <>
              <h4>Answer the poll</h4>
              {submitError && <div className="alert alert-danger">{submitError}</div>}
              <form onSubmit={handleSubmitAnswers}>
                {poll.questions.map((q, i) => (
                  <div key={q.id} className="mb-3">
                    <label className="form-label">
                      {i + 1}. {q.questionText}
                      <span className="badge bg-info text-dark ms-2" style={{ fontWeight: 'normal' }}>
                        {TYPE_LABEL[q.answerType] ?? q.answerType}
                      </span>
                    </label>
                    <AnswerInput
                      question={q}
                      value={answerValues[q.id]}
                      onChange={(val) => setAnswerValues((prev) => ({ ...prev, [q.id]: val }))}
                    />
                  </div>
                ))}
                <button className="btn btn-primary" type="submit" disabled={submitLoading}>
                  {submitLoading ? 'Submitting…' : 'Submit Answers'}
                </button>
              </form>
            </>
          )}
        </>
      )}
      </div>
      </div>
    </div>
  );
}
