/** Drawn for this app: a statement rising out of a wallet, with rupee coins. */
export function LoginArt() {
  return (
    <svg className="login-art" viewBox="0 0 440 400" aria-hidden="true">
      <ellipse cx="225" cy="368" rx="180" ry="18" fill="#17205a" opacity="0.35" />

      <g transform="rotate(-5 230 180)">
        <rect x="130" y="38" width="200" height="260" rx="12" fill="#fff" />
        <rect x="150" y="60" width="86" height="10" rx="5" fill="#17205a" />
        <rect x="150" y="80" width="54" height="8" rx="4" fill="#8fb4dd" />
        <path d="M150 178H310" stroke="#c9d8ea" strokeWidth="2" />
        <g fill="#25a18e">
          <rect x="156" y="148" width="18" height="30" rx="3" />
          <rect x="184" y="132" width="18" height="46" rx="3" />
          <rect x="212" y="142" width="18" height="36" rx="3" />
          <rect x="240" y="120" width="18" height="58" rx="3" />
          <rect x="268" y="104" width="18" height="74" rx="3" />
        </g>
        <path
          d="M165 134L193 116L221 124L249 100L286 78"
          fill="none"
          stroke="#f47230"
          strokeWidth="5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <circle cx="286" cy="78" r="7" fill="#f47230" />
      </g>

      <rect x="80" y="206" width="290" height="156" rx="22" fill="#1b2468" />
      <path d="M80 250V228a22 22 0 0 1 22-22h246a22 22 0 0 1 22 22v22Z" fill="#2a3690" />
      <path d="M96 346H354" stroke="#5c6bc9" strokeWidth="2" strokeDasharray="8 7" />
      <path d="M382 262H314a28 28 0 0 0 0 56h68a8 8 0 0 0 8-8v-40a8 8 0 0 0-8-8Z" fill="#3b49ad" />
      <circle cx="316" cy="290" r="11" fill="#f6c453" />

      <Coin x={78} y={130} r={50} />
      <Coin x={372} y={150} r={32} />
      <Coin x={60} y={326} r={36} />

      <g fill="#b7c9ee" opacity="0.75">
        <circle cx="30" cy="222" r="7" />
        <circle cx="356" cy="58" r="9" />
        <circle cx="408" cy="222" r="6" />
        <circle cx="112" cy="40" r="6" />
      </g>
    </svg>
  )
}

function Coin({ x, y, r }: { x: number; y: number; r: number }) {
  return (
    <g transform={`translate(${x} ${y}) scale(${r / 50})`}>
      <circle cy="6" r="50" fill="#b9791c" />
      <circle r="50" fill="#f6c453" />
      <circle r="39" fill="#fff4d2" />
      <path
        d="M-16 -22H17M-16 -9H17M-16 -22H-5C13 -22 13 4 -5 4H-15L9 25"
        fill="none"
        stroke="#a8650c"
        strokeWidth="6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </g>
  )
}
