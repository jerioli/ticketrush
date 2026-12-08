export function ApiErrorMessage({ error }: { error: unknown }) {
  if (!error) {
    return null;
  }
  const message = error instanceof Error ? error.message : 'Something went wrong. Please try again.';
  return <div className="error-banner" role="alert">{message}</div>;
}
