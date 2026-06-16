import { authFetch } from './auth';

export async function createPoll({ title, description, dueDate, questions }) {
  const body = {
    title,
    description: description || null,
    dueDate: dueDate ? `${dueDate}T00:00:00` : null,
    questions,
  };

  let res;
  try {
    res = await authFetch('/api/polls', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    });
  } catch {
    throw new Error('Not authenticated');
  }

  if (res.status === 401) throw new Error('Session expired. Please log in again.');
  if (res.status === 409) throw new Error('Poll with this title already exists');
  if (res.status === 400) {
    const data = await res.json().catch(() => null);
    throw new Error(data?.detail ?? 'Validation failed');
  }
  if (!res.ok) throw new Error('Failed to create poll');

  return res.json();
}
