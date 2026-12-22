import Button from './Button.jsx'

export default function ErrorState({
  title = 'Something went wrong',
  description = 'We could not load this part of Krikbuzz Live.',
  onRetry,
  className = '',
}) {
  return (
    <section className={`error-state ${className}`.trim()} role="alert">
      <span className="error-state__mark" aria-hidden="true">!</span>
      <div>
        <h2>{title}</h2>
        <p>{description}</p>
        <div className="error-state__actions">
          {onRetry && <Button onClick={onRetry}>Try again</Button>}
          <a className="button button--quiet" href="/">Back to home</a>
        </div>
      </div>
    </section>
  )
}
