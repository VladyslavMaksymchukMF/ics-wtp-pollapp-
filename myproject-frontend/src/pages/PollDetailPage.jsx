import { useState, useEffect } from 'react';
import { useParams, useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated, getCurrentUser } from '../api/auth';
import {
  getPoll, getPollResults, getMyAnswers,
  inviteUser, removeInvite, finishPoll, submitAnswers,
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

  if (!isAuthenticated()) return <Navigate to="/login" replace />;

  const currentUser = getCurrentUser();

  const [poll, setPoll] = useState(null);
  const [results, setResults] = useState(null);
  const [myAnswers, setMyAnswers] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [inviteInput, setInviteInput] = useState('');
  const [inviteError, setInviteError] = useState('');
  const [inviteLoading, setInviteLoading] = useState(false);
  const [confirmFinish, setConfirmFinish] = useState(false);

  const [answerValues, setAnswerValues] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitLoading, setSubmitLoading] = useState(false);

  useEffect(() => {
    const load = async () => {
      try {
        const pollData = await getPoll(id);
        setPoll(pollData);
        if (pollData.creatorUsername === currentUser.username) {
          setResults(await getPollResults(id));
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
      const [updatedPoll, updatedResults] = await Promise.all([
        finishPoll(id),
        getPollResults(id),
      ]);
      setPoll(updatedPoll);
      setResults(updatedResults);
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

  if (loading) return <div className="container" style={{ marginTop: 40 }}><p>Loading...</p></div>;

  if (error) {
    return (
      <div className="container" style={{ marginTop: 40 }}>
        <div className="alert alert-danger">{error}</div>
        <Link to="/" className="btn btn-default">Back</Link>
      </div>
    );
  }

  const isCreator = poll.creatorUsername === currentUser.username;
  const hasAnswered = myAnswers !== null && myAnswers.length > 0;

  return (
    <div className="container" style={{ maxWidth: 720, marginTop: 40 }}>
      <Link to="/" className="btn btn-default btn-sm" style={{ marginBottom: 20 }}>
        &larr; Back
      </Link>

      {/* ── Header ── */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <h2 style={{ marginTop: 0 }}>{poll.title}</h2>
        <span className={`label label-${poll.finished ? 'default' : 'success'}`} style={{ fontSize: 14 }}>
          {poll.finished ? 'Finished' : 'Active'}
        </span>
      </div>

      {poll.description && <p className="text-muted">{poll.description}</p>}

      <dl className="dl-horizontal">
        <dt>Creator</dt><dd>{poll.creatorUsername}</dd>
        <dt>Due date</dt><dd>{poll.dueDate ? poll.dueDate.slice(0, 10) : '—'}</dd>
        <dt>Questions</dt><dd>{poll.questions.length}</dd>
      </dl>

      <hr />

      {/* ══════════════ CREATOR VIEW ══════════════ */}
      {isCreator && (
        <>
          {/* Invited users */}
          <h4>Invited users</h4>
          {inviteError && <div className="alert alert-danger">{inviteError}</div>}

          {poll.invitedUsernames.length === 0 ? (
            <p className="text-muted">No users invited yet.</p>
          ) : (
            <ul className="list-group" style={{ marginBottom: 12 }}>
              {poll.invitedUsernames.map((u) => (
                <li key={u} className="list-group-item" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  {u}
                  {!poll.finished && (
                    <button
                      className="btn btn-danger btn-xs"
                      onClick={() => handleRemoveInvite(u)}
                    >
                      Remove
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}

          {!poll.finished && (
            <form onSubmit={handleInvite} style={{ display: 'flex', gap: 8, marginBottom: 24 }}>
              <input
                className="form-control"
                placeholder="Username to invite"
                value={inviteInput}
                onChange={(e) => setInviteInput(e.target.value)}
                required
                style={{ maxWidth: 260 }}
              />
              <button className="btn btn-default" type="submit" disabled={inviteLoading}>
                {inviteLoading ? 'Inviting…' : 'Invite'}
              </button>
            </form>
          )}

          {/* Finish poll */}
          {!poll.finished && (
            <div style={{ marginBottom: 24 }}>
              {!confirmFinish ? (
                <button className="btn btn-warning" onClick={() => setConfirmFinish(true)}>
                  Finish Poll
                </button>
              ) : (
                <span>
                  Close this poll?{' '}
                  <button className="btn btn-danger btn-sm" onClick={handleFinish}>Yes, close</button>
                  {' '}
                  <button className="btn btn-default btn-sm" onClick={() => setConfirmFinish(false)}>Cancel</button>
                </span>
              )}
            </div>
          )}

          <hr />

          {/* Results */}
          <h4>Results</h4>
          {results && results.length > 0 ? (
            results.map((qr) => (
              <div key={qr.questionId} className="panel panel-default" style={{ marginBottom: 12 }}>
                <div className="panel-heading">
                  <strong>{qr.questionText}</strong>
                  <span className="label label-info" style={{ marginLeft: 8 }}>
                    {TYPE_LABEL[qr.answerType] ?? qr.answerType}
                  </span>
                </div>
                <div className="panel-body" style={{ padding: '8px 16px' }}>
                  {qr.answers.length === 0 ? (
                    <span className="text-muted">No answers yet.</span>
                  ) : (
                    <table className="table table-condensed" style={{ marginBottom: 0 }}>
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
        </>
      )}

      {/* ══════════════ INVITED USER VIEW ══════════════ */}
      {!isCreator && (
        <>
          {hasAnswered ? (
            <>
              <div className="alert alert-success">Your answers have been submitted.</div>
              <h4>Your Answers</h4>
              <ol>
                {poll.questions.map((q) => {
                  const ans = myAnswers.find((a) => a.questionId === q.id);
                  return (
                    <li key={q.id} style={{ marginBottom: 8 }}>
                      <strong>{q.questionText}</strong>
                      <span className="label label-info" style={{ marginLeft: 6 }}>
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
                  <div key={q.id} className="form-group" style={{ marginBottom: 16 }}>
                    <label>
                      {i + 1}. {q.questionText}
                      <span className="label label-info" style={{ marginLeft: 8, fontWeight: 'normal' }}>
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
  );
}