import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <div className="content narrow">
      <h1>Page not found</h1>
      <p><Link to="/">Back to your work area</Link></p>
    </div>
  );
}
