import { authFetch } from './auth';

async function handleResponse(res) {
  if (res.status === 401) throw new Error('Session expired. Please log in again.');
  if (res.status === 404) throw new Error('Poll not found');
  if (res.status === 409) {
    const data = await res.json().catch(() => null);
    throw new Error(data?.detail ?? 'Conflict');
  }
  if (res.status === 400) {
    const data = await res.json().catch(() => null);
    throw new Error(data?.detail ?? 'Validation failed');
  }
  if (!res.ok) throw new Error('Request failed');
  return res;
}

async function apiFetch(path, options = {}) {
  try {
    return await authFetch(path, options);
  } catch (err) {
    // authFetch throws 'Not authenticated' when credentials are absent;
    // fetch() itself throws TypeError on network failure — both are non-recoverable without re-auth
    if (err.message === 'Not authenticated') throw new Error('Session expired. Please log in again.');
    throw new Error('Network error. Please check your connection and try again.');
  }
}

export async function getPolls() {
  const res = await apiFetch('/api/polls');
  return (await handleResponse(res)).json();
}

export async function getInvitedPolls() {
  const res = await apiFetch('/api/polls/invited');
  return (await handleResponse(res)).json();
}

export async function getPublicPolls() {
  const res = await apiFetch('/api/polls/public');
  return (await handleResponse(res)).json();
}

export async function getPoll(id) {
  const res = await apiFetch(`/api/polls/${id}`);
  return (await handleResponse(res)).json();
}

export async function createPoll({ title, description, dueDate, questions, isPublic }) {
  const res = await apiFetch('/api/polls', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      title,
      description: description || null,
      // Expand date-only picker value to end-of-day so today's date still passes @Future validation.
      // Assumes server and browser share the same timezone (true for same-host / Docker deployments).
      dueDate: dueDate ? `${dueDate}T23:59:59` : null,
      questions,
      public: isPublic ?? false,
    }),
  });
  if (res.status === 409) throw new Error('Poll with this title already exists');
  return (await handleResponse(res)).json();
}

export async function getUserStats() {
  const res = await apiFetch('/api/users/me/stats');
  return (await handleResponse(res)).json();
}

export async function getMyAnsweredPolls() {
  const res = await apiFetch('/api/users/me/polls/answered');
  return (await handleResponse(res)).json();
}

export async function inviteUser(pollId, username) {
  const res = await apiFetch(`/api/polls/${pollId}/invites`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username }),
  });
  return (await handleResponse(res)).json();
}

export async function removeInvite(pollId, username) {
  const res = await apiFetch(`/api/polls/${pollId}/invites/${encodeURIComponent(username)}`, {
    method: 'DELETE',
  });
  return (await handleResponse(res)).json();
}

export async function finishPoll(pollId) {
  const res = await apiFetch(`/api/polls/${pollId}/finish`, { method: 'POST' });
  return (await handleResponse(res)).json();
}

export async function updatePoll(pollId, { title, description, dueDate }) {
  const res = await apiFetch(`/api/polls/${pollId}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      title,
      description: description || null,
      dueDate: dueDate ? `${dueDate}T23:59:59` : null,
    }),
  });
  return (await handleResponse(res)).json();
}

export async function submitAnswers(pollId, answers) {
  const res = await apiFetch(`/api/polls/${pollId}/answers`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ answers }),
  });
  await handleResponse(res);
}

export async function getPollResults(pollId) {
  const res = await apiFetch(`/api/polls/${pollId}/answers`);
  return (await handleResponse(res)).json();
}

export async function getMyAnswers(pollId) {
  const res = await apiFetch(`/api/polls/${pollId}/my-answers`);
  return (await handleResponse(res)).json();
}

export async function getPollAggregates(pollId) {
  const res = await apiFetch(`/api/polls/${pollId}/aggregates`);
  return (await handleResponse(res)).json();
}