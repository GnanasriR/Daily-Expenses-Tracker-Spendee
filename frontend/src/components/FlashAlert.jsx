export default function FlashAlert({ message, category = 'info', onClose, style }) {
  if (!message) return null;
  return (
    <div
      className={`alert alert-${category} alert-dismissible fade show text-center mx-auto`}
      style={style}
      role="alert"
      aria-live="polite"
    >
      <span>{message}</span>
      {onClose && (
        <button
          type="button"
          className="btn-close"
          aria-label="Close"
          onClick={onClose}
        />
      )}
    </div>
  );
}
