import { useToast } from '../context/ToastContext';

export default function ToastRegion() {
  const { toasts, dismissToast } = useToast();
  return (
    <div id="spendee-toast-region" className="toast-region mb-2" aria-live="polite">
      {toasts.map((t) => (
        <div
          key={t.id}
          className={`alert alert-${t.category} alert-dismissible fade show shadow-sm mb-2`}
          role="status"
        >
          <span>{t.message}</span>
          <button
            type="button"
            className="btn-close"
            aria-label="Close"
            onClick={() => dismissToast(t.id)}
          />
        </div>
      ))}
    </div>
  );
}
