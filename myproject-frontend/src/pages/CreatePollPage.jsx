import { useState } from 'react';
import { useNavigate, Navigate, Link } from 'react-router-dom';
import { isAuthenticated } from '../api/auth';
import { createPoll } from '../api/polls';

const ANSWER_TYPES = ['TEXT', 'BOOLEAN', 'NUMERIC'];

export default function CreatePollPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ title: '', description: '', dueDate: '', isPublic: false });
  const [questions, setQuestions] = useState([{ questionText: '', answerType: 'TEXT' }]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  if (!isAuthenticated()) {
    return <Navigate to="/login" replace />;
  }

  const handleChange = (e) => {
    const { name, type, value, checked } = e.target;
    setForm({ ...form, [name]: type === 'checkbox' ? checked : value });
  };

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
      await createPoll({ ...form, questions, isPublic: form.isPublic });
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
    <div className="container py-4">
      <div className="row justify-content-center">
      <div className="col-12 col-md-8 col-lg-6">
      <h2>Create Poll</h2>
      {error && <div className="alert alert-danger">{error}</div>}
      <form onSubmit={handleSubmit}>
        <div className="mb-3">
          <label className="form-label">Title</label>
          <input
            className="form-control"
            name="title"
            value={form.title}
            onChange={handleChange}
            required
            maxLength={200}
          />
        </div>
        <div className="mb-3">
          <label className="form-label">Description</label>
          <textarea
            className="form-control"
            name="description"
            value={form.description}
            onChange={handleChange}
            rows={3}
          />
        </div>
        <div className="mb-3">
          <label className="form-label">Due Date</label>
          <input
            className="form-control"
            type="date"
            name="dueDate"
            value={form.dueDate}
            onChange={handleChange}
            min={today}
          />
        </div>

        <div className="mb-3 form-check">
          <input
            className="form-check-input"
            type="checkbox"
            id="isPublic"
            name="isPublic"
            checked={form.isPublic}
            onChange={handleChange}
          />
          <label className="form-check-label" htmlFor="isPublic">
            Make this poll public
          </label>
        </div>

        <div className="mb-3">
          <label className="form-label fw-bold">Questions</label>
          {questions.map((q, i) => (
            <div key={i} className="border rounded p-3 mb-2" style={{ background: '#fafafa' }}>
              <div className="d-flex gap-2 align-items-start">
                <div className="flex-grow-1">
                  <input
                    className="form-control"
                    placeholder={`Question ${i + 1}`}
                    value={q.questionText}
                    onChange={(e) => updateQuestion(i, 'questionText', e.target.value)}
                    required
                  />
                </div>
                <select
                  className="form-select"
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
            className="btn btn-outline-secondary btn-sm mt-1"
            onClick={addQuestion}
          >
            + Add Question
          </button>
        </div>

        <div className="d-flex gap-2 mt-3">
          <button className="btn btn-primary" type="submit" disabled={loading}>
            {loading ? 'Creating...' : 'Create Poll'}
          </button>
          <Link to="/" className="btn btn-secondary">Cancel</Link>
        </div>
      </form>
      </div>
      </div>
    </div>
  );
}
