import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { ApiErrorMessage } from '../components/ApiErrorMessage';

export function RegisterPage() {
  const navigate = useNavigate();
  const { register } = useAuth();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const submit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await register({ email, password, fullName: fullName || undefined });
      navigate('/');
    } catch (requestError) {
      setError(requestError);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <form className="auth-card" onSubmit={(event) => void submit(event)}>
        <p className="eyebrow">Start booking</p>
        <h1>Create your account</h1>
        <label>Name<input autoComplete="name" value={fullName} onChange={(event) => setFullName(event.target.value)} /></label>
        <label>Email<input autoComplete="email" required type="email" value={email} onChange={(event) => setEmail(event.target.value)} /></label>
        <label>Password<input autoComplete="new-password" minLength={8} required type="password" value={password} onChange={(event) => setPassword(event.target.value)} /></label>
        <button className="button button-wide" disabled={submitting} type="submit">{submitting ? 'Creating account...' : 'Create account'}</button>
        <ApiErrorMessage error={error} />
        <p className="form-footnote">Already have an account? <Link to="/login">Log in</Link>.</p>
      </form>
    </div>
  );
}
