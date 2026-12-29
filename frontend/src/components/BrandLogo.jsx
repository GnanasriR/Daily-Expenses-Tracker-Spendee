export default function BrandLogo({ size = 32 }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 64 64"
      width={size}
      height={size}
      aria-hidden="true"
      className="finbuddy-logo flex-shrink-0"
    >
      <defs>
        <linearGradient id="fbLogoBg" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="#10375c" />
          <stop offset="55%" stopColor="#145374" />
          <stop offset="100%" stopColor="#1e7a99" />
        </linearGradient>
        <linearGradient id="fbLogoAccent" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="#a3d2ca" />
          <stop offset="100%" stopColor="#e8f4f2" />
        </linearGradient>
      </defs>
      <rect x="2" y="2" width="60" height="60" rx="16" fill="url(#fbLogoBg)" />
      <rect
        x="2.75"
        y="2.75"
        width="58.5"
        height="58.5"
        rx="15.25"
        fill="none"
        stroke="url(#fbLogoAccent)"
        strokeOpacity="0.55"
        strokeWidth="1.5"
      />
      <path
        d="M12 49 Q32 41 52 17"
        fill="none"
        stroke="#a3d2ca"
        strokeOpacity="0.25"
        strokeWidth="2.5"
        strokeLinecap="round"
      />
      <text
        x="31"
        y="36"
        dominantBaseline="middle"
        textAnchor="middle"
        fill="#ffffff"
        fontFamily="'Plus Jakarta Sans', 'Segoe UI', system-ui, sans-serif"
        fontSize="27"
        fontWeight="800"
        letterSpacing="-1.5"
      >
        FB
      </text>
      <circle cx="51" cy="14" r="3.5" fill="url(#fbLogoAccent)" />
    </svg>
  );
}
