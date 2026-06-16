import { useState } from 'react';
import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated } from '../api/auth';
import { createPoll } from '../api/polls';

const ANSWER_TYPES = ['TEXT', 'BOOLEAN', 'NUMERIC'];

export default function CreatePollPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ title: '', description: '', dueDate: '' });
  const [questions, setQuestions] = useState([{ questionText: '', answerType: 'TEXT' }]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  if (!isAuthenticated()) {
    return <Navigate to="/login" replace />;
  }

  const handleChange = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const addQuestion = () =>
    setQuestions([...questions, { questionText: '', answerType: 'TEXT' }]);

  const removeQuestion = (index) =>
    setQuestions(questions.filter((_, i) => i !== index));

  const updateQuestion = (index, field, value) =>
    setQuestions(questions.map((q, i) => (i === index ? { ...q, [field]: value } : q)));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await createPoll({ ...form, questions });
      navigate('/');
    } catch (err) {
      if (err.message.includes('Session expired')) navigate('/login');
      else setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const today = new Date().toISOString().split('T')[0];

  return (
    <div className="container" style={{ maxWidth: 560, marginTop: 60 }}>
      <h2>Create Poll</h2>
      {error && <div className="alert alert-danger">{error}</div>}
      <form onSubmit={handleSubmit}>
        <div className="form-group">
          <label>Title</label>
          <input
            className="form-control"
            name="title"
            value={form.title}
            onChange={handleChange}
            required
            maxLength={200}
          />
        </div>
        <div className="form-group" style={{ marginTop: 12 }}>
          <label>Description</label>
          <textarea
            className="form-control"
            name="description"
            value={form.description}
            onChange={handleChange}
            rows={3}
          />
        </div>
        <div className="form-group" style={{ marginTop: 12 }}>
          <label>Due Date</label>
          <input
            className="form-control"
            type="date"
            name="dueDate"
            value={form.dueDate}
            onChange={handleChange}
            min={today}
          />
        </div>

        <div style={{ marginTop: 20 }}>
          <label><strong>Questions</strong></label>
          {questions.map((q, i) => (
            <div
              key={i}
              style={{
                border: '1px solid #ddd',
                borderRadius: 4,
                padding: 12,
                marginTop: 8,
                background: '#fafafa',
              }}
            >
              <div style={{ display: 'flex', gap: 8, alignItems: 'flex-start' }}>
                <div style={{ flex: 1 }}>
                  <input
                    className="form-control"
                    placeholder={`Question ${i + 1}`}
                    value={q.questionText}
                    onChange={(e) => updateQuestion(i, 'questionText', e.target.value)}
                    required
                  />
                </div>
                <select
                  className="form-control"
                  style={{ width: 130 }}
                  value={q.answerType}
                  onChange={(e) => updateQuestion(i, 'answerType', e.target.value)}
                >
                  {ANSWER_TYPES.map((t) => (
                    <option key={t} value={t}>{t}</option>
                  ))}
                </select>
                {questions.length > 1 && (
                  <button
                    type="button"
                    className="btn btn-danger btn-sm"
                    onClick={() => removeQuestion(i)}
                  >
                    Remove
                  </button>
                )}
              </div>
            </div>
          ))}
          <button
            type="button"
            className="btn btn-default"
            style={{ marginTop: 8 }}
            onClick={addQuestion}
          >
            + Add Question
          </button>
        </div>

        <div style={{ marginTop: 20 }}>
          <button className="btn btn-primary" type="submit" disabled={loading}>
            {loading ? 'Creating...' : 'Create Poll'}
          </button>
          <Link to="/" className="btn btn-default" style={{ marginLeft: 8 }}>
            Cancel
          </Link>
        </div>
      </form>
    </div>
  );
}
